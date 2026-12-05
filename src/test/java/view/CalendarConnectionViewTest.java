package view;

import data_access.InMemoryCalendarEventDataAccessObject;
import entity.CalendarEvent;
import interface_adapter.google_calendar.CalendarController;
import interface_adapter.google_calendar.CalendarPresenter;
import interface_adapter.google_calendar.CalendarViewModel;
import org.junit.jupiter.api.Test;
import use_case.google_calendar.CalendarAccessException;
import use_case.google_calendar.CalendarConnectionAccess;
import use_case.google_calendar.CalendarEventDataAccessInterface;
import use_case.google_calendar.CalendarInteractor;

import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class CalendarConnectionViewTest {
    @Test
    void onlyExplicitConnectAuthorizesAndDisconnectAffectsOnlyTheSignedInAccount() throws Exception {
        CalendarFixture calendar = new CalendarFixture();
        CalendarView alice = open(calendar, "alice", () -> true);
        CalendarView bob = open(calendar, "bob", () -> true);
        await(() -> button(alice, "Connect Google Calendar").isEnabled()
                && button(bob, "Connect Google Calendar").isEnabled());
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(button(alice, "Refresh").isEnabled());
            assertEquals(0, calendar.connections);
            assertEquals(0, calendar.reads);
            button(alice, "Connect Google Calendar").doClick(0);
        });
        await(() -> button(alice, "Disconnect Google Calendar").isEnabled());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(Set.of("alice"), calendar.connected);
            assertEquals(1, calendar.connections);
            assertEquals(1, calendar.reads);
            assertFalse(button(bob, "Refresh").isEnabled());
            button(alice, "Disconnect Google Calendar").doClick(0);
        });
        await(() -> button(alice, "Connect Google Calendar").isEnabled());
        assertTrue(calendar.connected.isEmpty());
    }

    @Test
    void cancelledConnectionLeavesTheViewDisconnected() throws Exception {
        CalendarFixture calendar = new CalendarFixture();
        calendar.failConnection = true;
        CalendarView view = open(calendar, "alice", () -> true);
        await(() -> button(view, "Connect Google Calendar").isEnabled());
        SwingUtilities.invokeAndWait(() -> button(view, "Connect Google Calendar").doClick(0));
        await(() -> button(view, "Connect Google Calendar").isEnabled());
        assertEquals(0, calendar.reads);
        assertTrue(calendar.connected.isEmpty());
    }

    @Test
    void previousSessionCannotRenderAQueryThatCompletesAfterLogout() throws Exception {
        CalendarFixture calendar = new CalendarFixture();
        calendar.connected.add("alice");
        calendar.blockRead = true;
        Instant start = Instant.now().plusSeconds(3600);
        calendar.store.createEvent("alice", new CalendarEvent(null, "primary", "Private",
                "", start.atZone(ZoneOffset.UTC), start.plusSeconds(3600).atZone(ZoneOffset.UTC)));
        AtomicBoolean active = new AtomicBoolean(true);
        CountDownLatch staleCompletion = new CountDownLatch(1);
        CalendarView view = open(calendar, "alice", () -> {
            boolean current = active.get();
            if (!current && SwingUtilities.isEventDispatchThread()) {
                staleCompletion.countDown();
            }
            return current;
        });
        assertTrue(calendar.entered.await(5, TimeUnit.SECONDS));
        active.set(false);
        calendar.release.countDown();
        assertTrue(staleCompletion.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            JList<?> rows = (JList<?>) find(view, component -> component instanceof JList);
            assertEquals(0, rows.getModel().getSize());
        });
    }

    private static CalendarView open(CalendarFixture calendar, String account, BooleanSupplier current) throws Exception {
        CalendarView[] result = new CalendarView[1];
        SwingUtilities.invokeAndWait(() -> {
            CalendarViewModel model = new CalendarViewModel();
            CalendarController controller = new CalendarController(
                    new CalendarInteractor(account, ZoneOffset.UTC, calendar, new CalendarPresenter(model), calendar));
            result[0] = new CalendarView(controller, model, ZoneOffset.UTC, current);
        });
        return result[0];
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        AtomicBoolean ready = new AtomicBoolean();
        do {
            SwingUtilities.invokeAndWait(() -> ready.set(condition.getAsBoolean()));
            if (ready.get()) {
                return;
            }
            Thread.sleep(10);
        } while (System.nanoTime() < deadline);
        fail("Calendar operation did not finish");
    }

    private static JButton button(Container view, String text) {
        return (JButton) find(view, component -> component instanceof JButton
                && text.equals(((JButton) component).getText()));
    }

    private static Component find(Container view, Predicate<Component> matches) {
        for (Component child : view.getComponents()) {
            if (matches.test(child)) {
                return child;
            }
            if (child instanceof Container) {
                Component result = find((Container) child, matches);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }

    private static final class CalendarFixture implements CalendarConnectionAccess, CalendarEventDataAccessInterface {
        final Set<String> connected = new HashSet<>();
        final InMemoryCalendarEventDataAccessObject store = new InMemoryCalendarEventDataAccessObject(Clock.systemUTC());
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        boolean blockRead;
        boolean failConnection;
        int connections;
        int reads;

        @Override
        public boolean isConnected(String userId) { return connected.contains(userId); }

        @Override
        public void connect(String userId) {
            if (failConnection) {
                throw new CalendarAccessException("Google authorization did not complete.");
            }
            connections++;
            connected.add(userId);
        }

        @Override
        public void disconnect(String userId) { connected.remove(userId); }

        @Override
        public List<CalendarEvent> getUpcomingEvents(String userId) { return store.getUpcomingEvents(userId); }

        @Override
        public List<CalendarEvent> getEvents(String userId, Instant from, Instant until) {
            reads++;
            if (blockRead) {
                entered.countDown();
                try {
                    assertTrue(release.await(5, TimeUnit.SECONDS));
                }
                catch (InterruptedException failure) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(failure);
                }
            }
            return store.getEvents(userId, from, until);
        }

        @Override
        public CalendarEvent createEvent(String userId, CalendarEvent event) { return store.createEvent(userId, event); }

        @Override
        public CalendarEvent updateEvent(String userId, CalendarEvent event) { return store.updateEvent(userId, event); }

        @Override
        public void deleteEvent(String userId, String calendarId, String eventId) {
            store.deleteEvent(userId, calendarId, eventId);
        }
    }
}
