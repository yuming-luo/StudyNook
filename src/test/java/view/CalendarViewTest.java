package view;

import data_access.InMemoryCalendarEventDataAccessObject;
import entity.CalendarEvent;
import interface_adapter.google_calendar.CalendarController;
import interface_adapter.google_calendar.CalendarPresenter;
import interface_adapter.google_calendar.CalendarViewModel;
import org.junit.jupiter.api.Test;
import use_case.google_calendar.CalendarInteractor;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class CalendarViewTest {
    @Test
    void loadsEventsAndDisablesActionsForReadOnlySelection() throws Exception {
        ZoneOffset zone = ZoneOffset.UTC;
        ZonedDateTime today = LocalDate.now(zone).atStartOfDay(zone);
        InMemoryCalendarEventDataAccessObject store = new InMemoryCalendarEventDataAccessObject(
                Clock.fixed(today.plusHours(8).toInstant(), zone));
        store.createEvent("alice", new CalendarEvent(null, "primary", "Exam", "Room 12",
                today, today.plusDays(1), true, false, false));
        CountDownLatch loaded = new CountDownLatch(1);
        CalendarView[] panel = new CalendarView[1];
        SwingUtilities.invokeAndWait(() -> {
            CalendarViewModel model = new CalendarViewModel();
            CalendarController controller = new CalendarController(
                    new CalendarInteractor("alice", zone, store, new CalendarPresenter(model)));
            panel[0] = new CalendarView(controller, model, zone);
            JButton refresh = button(panel[0], "Refresh");
            refresh.addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) {
                    loaded.countDown();
                }
            });
        });
        assertTrue(loaded.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            JList<?> rows = (JList<?>) find(panel[0], component -> component instanceof JList);
            assertEquals(1, rows.getModel().getSize());
            rows.setSelectedIndex(0);
            assertFalse(button(panel[0], "Edit").isEnabled());
            assertFalse(button(panel[0], "Delete").isEnabled());
            JTextArea details = (JTextArea) find(panel[0], component -> component instanceof JTextArea);
            assertEquals("Room 12", details.getText());
        });
    }

    @Test
    void defaultsToDisplayedRangeAndRefreshKeepsTheActiveMode() throws Exception {
        ZoneOffset zone = ZoneOffset.UTC;
        ZonedDateTime today = LocalDate.now(zone).atStartOfDay(zone);
        InMemoryCalendarEventDataAccessObject store = new InMemoryCalendarEventDataAccessObject(
                Clock.fixed(today.plusHours(12).toInstant(), zone));
        store.createEvent("alice", new CalendarEvent(null, "primary", "Earlier today", "",
                today.plusHours(8), today.plusHours(9)));
        store.createEvent("alice", new CalendarEvent(null, "primary", "Tomorrow", "",
                today.plusDays(1), today.plusDays(1).plusHours(1)));
        CalendarView[] panel = new CalendarView[1];

        waitForLoad(panel, () -> {
            CalendarViewModel model = new CalendarViewModel();
            CalendarController controller = new CalendarController(
                    new CalendarInteractor("alice", zone, store, new CalendarPresenter(model)));
            panel[0] = new CalendarView(controller, model, zone);
        });
        assertModeAndCount(panel[0], "Viewing: Date range", 2);
        waitForLoad(panel, () -> button(panel[0], "Upcoming").doClick(0));
        assertModeAndCount(panel[0], "Viewing: Upcoming", 1);
        waitForLoad(panel, () -> button(panel[0], "Refresh").doClick(0));
        assertModeAndCount(panel[0], "Viewing: Upcoming", 1);
        waitForLoad(panel, () -> button(panel[0], "Show range").doClick(0));
        assertModeAndCount(panel[0], "Viewing: Date range", 2);

        // Editing an unapplied date field should leave the loaded range intact on refresh.
        waitForLoad(panel, () -> {
            JTextField from = (JTextField) find(panel[0], component -> component instanceof JTextField);
            from.setText(today.plusDays(1).toLocalDate().toString());
            button(panel[0], "Refresh").doClick(0);
        });
        assertModeAndCount(panel[0], "Viewing: Date range", 2);
    }

    @Test
    void controlsFitTheDefaultContentAreaAndRemainReachableOnResize() throws Exception {
        ZoneOffset zone = ZoneOffset.UTC;
        ZonedDateTime date = LocalDate.now(zone).atStartOfDay(zone);
        InMemoryCalendarEventDataAccessObject store = new InMemoryCalendarEventDataAccessObject(Clock.systemUTC());
        store.createEvent("alice", new CalendarEvent(null, "primary", "Long event title ".repeat(25), "",
                date, date.plusDays(1)));
        CalendarView[] panel = new CalendarView[1];
        waitForLoad(panel, () -> {
            CalendarViewModel model = new CalendarViewModel();
            panel[0] = new CalendarView(new CalendarController(
                    new CalendarInteractor("alice", zone, store, new CalendarPresenter(model))), model, zone);
        });

        SwingUtilities.invokeAndWait(() -> {
            CalendarView calendar = panel[0];
            JScrollPane scroll = new JScrollPane(calendar);
            resize(scroll, 675, 475);
            assertFalse(scroll.getHorizontalScrollBar().isVisible());
            assertFalse(scroll.getVerticalScrollBar().isVisible());
            for (String label : new String[]{"Upcoming", "Show range", "Refresh", "New event", "Edit", "Delete"}) {
                JButton control = button(calendar, label);
                Rectangle bounds = SwingUtilities.convertRectangle(control.getParent(), control.getBounds(), calendar);
                assertTrue(scroll.getViewport().getViewRect().contains(bounds), label);
            }

            resize(scroll, 300, 240);
            assertTrue(scroll.getVerticalScrollBar().isVisible());
            assertTrue(scroll.getHorizontalScrollBar().isVisible());
            JButton delete = button(calendar, "Delete");
            Rectangle deleteBounds = SwingUtilities.convertRectangle(delete.getParent(), delete.getBounds(), calendar);
            calendar.scrollRectToVisible(deleteBounds);
            assertTrue(scroll.getViewport().getViewRect().contains(deleteBounds));

            resize(scroll, 850, 550);
            assertFalse(scroll.getHorizontalScrollBar().isVisible());
            assertFalse(scroll.getVerticalScrollBar().isVisible());
            assertTrue(scroll.getViewport().getViewRect().contains(deleteBounds));
        });
    }

    private static void resize(JScrollPane scroll, int width, int height) {
        scroll.setSize(width, height);
        layout(scroll);
        layout(scroll);
    }

    private static void layout(Container component) {
        component.doLayout();
        for (Component child : component.getComponents()) {
            if (child instanceof Container) {
                layout((Container) child);
            }
        }
    }

    private static void waitForLoad(CalendarView[] panel, Runnable start) throws Exception {
        CountDownLatch loaded = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            start.run();
            JButton refresh = button(panel[0], "Refresh");
            assertFalse(refresh.isEnabled());
            refresh.addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) {
                    loaded.countDown();
                }
            });
        });
        assertTrue(loaded.await(5, TimeUnit.SECONDS));
    }

    private static void assertModeAndCount(CalendarView view, String mode, int count) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertNotNull(find(view, component -> component instanceof JLabel
                    && ((JLabel) component).getText() != null
                    && ((JLabel) component).getText().startsWith(mode)));
            JList<?> rows = (JList<?>) find(view, component -> component instanceof JList);
            assertEquals(count, rows.getModel().getSize());
        });
    }

    private static JButton button(Container parent, String label) {
        return (JButton) find(parent, component -> component instanceof JButton
                && label.equals(((JButton) component).getText()));
    }

    private static Component find(Container parent, Predicate<Component> matches) {
        for (Component child : parent.getComponents()) {
            if (matches.test(child)) {
                return child;
            }
            if (child instanceof Container) {
                Component found = find((Container) child, matches);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
