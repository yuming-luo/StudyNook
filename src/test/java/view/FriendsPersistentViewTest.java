package view;

import entity.FriendRequest;
import interface_adapter.friends.FriendsController;
import interface_adapter.friends.FriendsPresenter;
import interface_adapter.friends.FriendsViewModel;
import org.junit.jupiter.api.Test;
import use_case.friends.FriendsDataAccessInterface;
import use_case.friends.FriendsInteractor;

import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class FriendsPersistentViewTest {
    @Test
    void defaultSizeFitsControlsAndStaleRequestCannotPopulateTheView() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch ignoredResponse = new CountDownLatch(1);
        AtomicBoolean active = new AtomicBoolean(true);

        FriendsDataAccessInterface store = new FriendsDataAccessInterface() {
            @Override
            public List<String> findUsernames(String query) { return List.of(); }

            @Override
            public List<FriendRequest> findRequests(String participant) {
                assertFalse(SwingUtilities.isEventDispatchThread());
                started.countDown();
                try {
                    assertTrue(release.await(5, TimeUnit.SECONDS));
                }
                catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(exception);
                }
                return List.of(new FriendRequest("alice", "bob", FriendRequest.Status.ACCEPTED));
            }

            @Override
            public FriendRequest findBetween(String first, String second) { return null; }

            @Override
            public boolean replace(String first, String second, FriendRequest expected, FriendRequest replacement) {
                return false;
            }
        };

        FriendsView[] view = new FriendsView[1];
        SwingUtilities.invokeAndWait(() -> {
            FriendsViewModel model = new FriendsViewModel();
            view[0] = new FriendsView(new FriendsController(new FriendsInteractor("alice", store,
                    new FriendsPresenter(model))), model, () -> {
                        if (!active.get() && SwingUtilities.isEventDispatchThread()) {
                            ignoredResponse.countDown();
                        }
                        return active.get();
                    });
            JScrollPane scroll = new JScrollPane(view[0]);
            scroll.setSize(675, 475);
            layout(scroll);
            layout(scroll);
            assertFalse(scroll.getHorizontalScrollBar().isVisible());
            assertFalse(scroll.getVerticalScrollBar().isVisible());
            for (String name : List.of("Search", "Refresh", "Send request", "Remove", "Accept", "Decline")) {
                Component button = find(view[0], c -> c instanceof JButton && name.equals(((JButton)c).getText()));
                assertNotNull(button);
                Rectangle bounds = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), view[0]);
                assertTrue(scroll.getViewport().getViewRect().contains(bounds));
            }
        });

        assertTrue(started.await(5, TimeUnit.SECONDS));
        active.set(false);
        release.countDown();
        assertTrue(ignoredResponse.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            JList<?> rows = (JList<?>) find(view[0], c -> c instanceof JList
                    && "Friends".equals(c.getAccessibleContext().getAccessibleName()));
            assertNotNull(rows);
            assertEquals(0, rows.getModel().getSize());
        });
    }

    private static void layout(Container root) {
        root.doLayout();
        for (Component child : root.getComponents()) {
            if (child instanceof Container) {
                layout((Container) child);
            }
        }
    }

    private static Component find(Container root, Predicate<Component> match) {
        for (Component child : root.getComponents()) {
            if (match.test(child)) {
                return child;
            }
            if (child instanceof Container) {
                Component result = find((Container)child, match);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }
}
