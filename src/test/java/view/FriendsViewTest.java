package view;

import data_access.InMemoryFriendsDataAccessObject;
import interface_adapter.friends.FriendsController;
import interface_adapter.friends.FriendsPresenter;
import interface_adapter.friends.FriendsViewModel;
import org.junit.jupiter.api.Test;
import use_case.friends.FriendsInteractor;

import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FriendsViewTest {
    @Test
    void buttonsSendAndAcceptAcrossTwoScreens() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            InMemoryFriendsDataAccessObject store = new InMemoryFriendsDataAccessObject(() -> List.of("alice", "bob"));
            FriendsView alice = screen("alice", store);
            FriendsView bob = screen("bob", store);

            JTextField query = (JTextField) find(alice, c -> c instanceof JTextField);
            query.setText("bob");
            button(alice, "Search").doClick(0);
            list(alice, "Search results").setSelectedIndex(0);
            button(alice, "Send request").doClick(0);
            assertEquals("bob", list(alice, "Outgoing").getModel().getElementAt(0));

            button(bob, "Refresh").doClick(0);
            list(bob, "Incoming").setSelectedIndex(0);
            button(bob, "Accept").doClick(0);
            assertEquals("alice", list(bob, "Friends").getModel().getElementAt(0));
            button(alice, "Refresh").doClick(0);
            assertEquals("bob", list(alice, "Friends").getModel().getElementAt(0));
        });
    }

    private static FriendsView screen(String username, InMemoryFriendsDataAccessObject store) {
        FriendsViewModel model = new FriendsViewModel();
        return new FriendsView(new FriendsController(new FriendsInteractor(username, store,
                new FriendsPresenter(model))), model);
    }

    private static JButton button(Container view, String name) {
        return (JButton) find(view, c -> c instanceof JButton && name.equals(((JButton) c).getText()));
    }

    private static JList<?> list(Container view, String name) {
        return (JList<?>) find(view, c -> c instanceof JList && name.equals(c.getAccessibleContext().getAccessibleName()));
    }

    private static Component find(Container parent, Predicate<Component> predicate) {
        for (Component child : parent.getComponents()) {
            if (predicate.test(child)) {
                return child;
            }
            if (child instanceof Container) {
                Component found = find((Container) child, predicate);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
