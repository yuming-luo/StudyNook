package view;

import interface_adapter.friends.FriendsController;
import interface_adapter.friends.FriendsViewModel;
import use_case.friends.FriendsInputData.Action;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.BooleanSupplier;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;

/** Friends screen hosted in the application's JavaFX navigation. */
public final class FriendsView extends JPanel implements Scrollable {
    private static final int COMPACT_WIDTH = 420;
    private static final int COMPACT_HEIGHT = 350;
    private final JTextField query = new JTextField(16);
    private final JList<String> results = newList("Search results");
    private final JList<String> incoming = newList("Incoming");
    private final JList<String> outgoing = newList("Outgoing");
    private final JList<String> friends = newList("Friends");
    private final JLabel message = new JLabel(" ");

    private final FriendsController controller;
    private final FriendsViewModel viewModel;
    private final BooleanSupplier sessionActive;
    private final JButton search = new JButton("Search");
    private final JButton refresh = new JButton("Refresh");
    private final Map<JButton, JList<String>> actionButtons = new LinkedHashMap<>();
    private boolean busy;

    public FriendsView(FriendsController controller, FriendsViewModel viewModel) {
        this(controller, viewModel, null);
    }

    public FriendsView(FriendsController controller, FriendsViewModel viewModel, BooleanSupplier sessionActive) {
        super(new BorderLayout(8, 8));
        this.controller = controller;
        this.viewModel = viewModel;
        this.sessionActive = sessionActive;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        search.addActionListener(event -> run(Action.SEARCH, query.getText()));
        query.addActionListener(event -> run(Action.SEARCH, query.getText()));
        refresh.addActionListener(event -> run(Action.REFRESH, ""));
        JLabel label = new JLabel("Username");
        label.setLabelFor(query);
        JPanel searchBar = new JPanel(new FlowLayout(FlowLayout.LEADING));
        searchBar.add(label);
        searchBar.add(query);
        searchBar.add(search);
        searchBar.add(refresh);
        add(searchBar, BorderLayout.NORTH);

        JPanel sections = new JPanel(new GridLayout(2, 2, 8, 8));
        sections.add(section("Search results", results,
                actionButton("Send request", results, Action.SEND)));
        sections.add(section("Friends", friends,
                actionButton("Remove", friends, Action.REMOVE)));
        sections.add(section("Incoming requests", incoming,
                actionButton("Accept", incoming, Action.ACCEPT),
                actionButton("Decline", incoming, Action.DECLINE)));
        sections.add(section("Outgoing requests", outgoing));
        add(sections, BorderLayout.CENTER);
        add(message, BorderLayout.SOUTH);

        if (sessionActive == null) {
            viewModel.addPropertyChangeListener(event -> render(viewModel));
        }
        run(Action.REFRESH, "");
    }

    private static JList<String> newList(String name) {
        JList<String> list = new JList<>();
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.getAccessibleContext().setAccessibleName(name);
        return list;
    }

    private static JPanel section(String title, JList<String> list, JButton... buttons) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder(title));
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING));
        for (JButton button : buttons) {
            actions.add(button);
        }
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JButton actionButton(String name, JList<String> list, Action action) {
        JButton button = new JButton(name);
        actionButtons.put(button, list);
        button.setEnabled(false);
        list.addListSelectionListener(event -> button.setEnabled(!busy && list.getSelectedValue() != null));
        button.addActionListener(event -> {
            String username = list.getSelectedValue();
            if (username != null) {
                run(action, username);
            }
        });
        return button;
    }

    private void run(Action action, String value) {
        if (sessionActive == null) {
            controller.execute(action, value);
            return;
        }
        if (busy || !sessionActive.getAsBoolean()) {
            return;
        }
        setBusy(true);
        message.setText("Loading Friends…");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                if (sessionActive.getAsBoolean()) {
                    controller.execute(action, value);
                }
                return null;
            }

            @Override
            protected void done() {
                if (!sessionActive.getAsBoolean()) {
                    return;
                }
                try {
                    get();
                    render(viewModel);
                }
                catch (InterruptedException failure) {
                    Thread.currentThread().interrupt();
                    message.setText("Friends request interrupted.");
                }
                catch (ExecutionException failure) {
                    message.setText("Could not load Friends. Try Refresh.");
                }
                finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    private void setBusy(boolean value) {
        busy = value;
        search.setEnabled(!busy);
        refresh.setEnabled(!busy);
        query.setEnabled(!busy);
        actionButtons.forEach((button, list) -> button.setEnabled(!busy && list.getSelectedValue() != null));
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(COMPACT_WIDTH, Math.max(COMPACT_HEIGHT, getMinimumSize().height));
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getParent() != null && getParent().getWidth() >= COMPACT_WIDTH;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return getParent() != null && getParent().getHeight() >= getPreferredSize().height;
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(16, (orientation == SwingConstants.VERTICAL ? visible.height : visible.width) - 16);
    }

    private void render(FriendsViewModel viewModel) {
        update(results, viewModel.getSearchResults());
        update(incoming, viewModel.getIncoming());
        update(outgoing, viewModel.getOutgoing());
        update(friends, viewModel.getFriends());
        message.setText(viewModel.getMessage().isEmpty() ? " " : viewModel.getMessage());
        message.setForeground(viewModel.isError() ? new Color(155, 31, 31) : getForeground());
    }

    private static void update(JList<String> list, List<String> values) {
        String selected = list.getSelectedValue();
        list.setListData(values.toArray(new String[0]));
        list.setSelectedValue(selected, false);
    }
}
