package view;

import interface_adapter.view_study_history.ViewStudyHistoryController;
import interface_adapter.view_study_history.ViewStudyHistoryPresenter;
import interface_adapter.view_study_history.ViewStudyHistoryViewModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import use_case.view_study_history.StudyHistoryEntry;
import use_case.view_study_history.StudySessionDataAccessInterface;
import use_case.view_study_history.ViewStudyHistoryInteractor;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ViewStudyHistoryPanelTest {
    private final AtomicReference<List<StudyHistoryEntry>> sessions = new AtomicReference<>(List.of(
            new StudyHistoryEntry(LocalDateTime.parse("2026-12-03T10:48:14.817760"), 35L, "Tea"),
            new StudyHistoryEntry(LocalDateTime.parse("2026-12-02T00:00:00"), 1, "Water"),
            new StudyHistoryEntry(LocalDateTime.parse("2026-12-03T23:59:59"), 30L, "Tea"),
            new StudyHistoryEntry(LocalDateTime.parse("2026-12-04T00:00:00"), 15L, "Coffee"),
            new StudyHistoryEntry(LocalDateTime.parse("2026-12-02T23:59:59"), 15L, "Water"),
            new StudyHistoryEntry(LocalDateTime.parse("2026-12-04T09:00:00"), 30L, "Tea")));
    private ViewStudyHistoryPanel panel;

    @BeforeEach
    void createPanel() throws Exception {
        ViewStudyHistoryViewModel model = new ViewStudyHistoryViewModel();
        StudySessionDataAccessInterface dao = new StudySessionDataAccessInterface() {
            @Override public List<StudyHistoryEntry> getCompletedSessions() { return sessions.get(); }
            @Override public void addSession(StudyHistoryEntry entry) { throw new UnsupportedOperationException(); }
        };
        ViewStudyHistoryInteractor interactor = new ViewStudyHistoryInteractor(dao, new ViewStudyHistoryPresenter(model));
        panel = onEdt(() -> new ViewStudyHistoryPanel(model, new ViewStudyHistoryController(interactor)));
    }

    @Test
    void datesAreInclusiveAndBothButtonsSupportClearing() throws Exception {
        apply("2026-12-02", "2026-12-02", "Filter History");
        awaitLabel("Total Study Time: 1 min 15 sec");
        assertEquals(2, onEdt(() -> table().getRowCount()));

        apply("2026-12-02", "2026-12-03", "Refresh History");
        awaitLabel("Sessions: 4");

        apply("2026-12-01", "2026-12-01", "Filter History");
        awaitLabel("Sessions: 0");
        assertTrue(onEdt(() -> components(panel, JLabel.class).stream()
                .anyMatch(label -> label.isVisible() && label.getText().equals("No study sessions found."))));

        apply("", "", "Refresh History");
        awaitLabel("Total Study Time: 3 min 5 sec");
        assertEquals(6, onEdt(() -> table().getRowCount()));
    }

    @Test
    void invalidFieldsDoNotChangeTheRangeUsedForAutomaticRefresh() throws Exception {
        apply("2026-12-02", "2026-12-02", "Filter History");
        awaitLabel("Sessions: 2");
        apply("2026-12-03", "2026-12-02", "Refresh History");
        awaitLabel("Start date must not be after end date.");
        apply("2026-02-30", "2026-12-03", "Filter History");
        awaitLabel("Enter both dates as yyyy-MM-dd or clear both fields.");
        assertEquals(2, onEdt(() -> table().getRowCount()));

        List<StudyHistoryEntry> updated = new ArrayList<>(sessions.get());
        updated.add(new StudyHistoryEntry(LocalDateTime.parse("2026-12-04T11:00:00"), 99L, "Tea"));
        updated.add(new StudyHistoryEntry(LocalDateTime.parse("2026-12-02T11:00:00"), 10L, "Tea"));
        sessions.set(updated);
        onEdt(() -> {
            panel.refreshSavedStudy();
            return null;
        });
        awaitLabel("Total Study Time: 1 min 25 sec");
        assertEquals(3, onEdt(() -> table().getRowCount()));
    }

    @Test
    void rendersExactDurationsAndLocalTimestampsWithControlsInsideThePanel() throws Exception {
        apply("", "", "Refresh History");
        awaitLabel("Total Study Time: 3 min 5 sec");
        onEdt(() -> {
            panel.setSize(450, 450);
            layout(panel);
            for (String name : List.of("Filter History", "Refresh History")) {
                JButton button = button(name);
                Rectangle bounds = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), panel);
                assertTrue(bounds.width > 0 && panel.getVisibleRect().contains(bounds));
            }
            JTable table = table();
            assertEquals("Dec 3, 2026, 10:48 AM", rendered(table, 0, 0));
            assertEquals("35 sec", rendered(table, 0, 2));
            assertEquals("1 min", rendered(table, 1, 2));
            JLabel header = (JLabel) table.getTableHeader().getDefaultRenderer()
                    .getTableCellRendererComponent(table, "Duration", false, false, -1, 2);
            assertEquals("Duration", header.getText());
            assertEquals(new Color(0x40513B), header.getForeground());
            assertEquals(new Color(0xDCE5CC), header.getBackground());

            // Keep data typed so a sorter can compare dates and durations numerically.
            table.setAutoCreateRowSorter(true);
            table.getRowSorter().toggleSortOrder(0);
            assertEquals(LocalDateTime.parse("2026-12-02T00:00:00"), table.getValueAt(0, 0));
            table.getRowSorter().toggleSortOrder(2);
            assertEquals(15L, table.getValueAt(0, 2));
            assertEquals(60L, table.getValueAt(table.getRowCount() - 1, 2));
            return null;
        });
    }

    private JButton button(String name) {
        return components(panel, JButton.class).stream().filter(b -> name.equals(b.getText()))
                .findFirst().orElseThrow();
    }

    private JTable table() {
        return components(panel, JTable.class).get(0);
    }

    private void apply(String start, String end, String button) throws Exception {
        onEdt(() -> {
            List<JTextField> dates = components(panel, JTextField.class);
            dates.get(0).setText(start);
            dates.get(1).setText(end);
            button(button).doClick(0);
            return null;
        });
    }

    private void awaitLabel(String text) throws Exception {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(4);
        do {
            if (onEdt(() -> components(panel, JLabel.class).stream().anyMatch(label -> text.equals(label.getText())))) {
                return;
            }
            Thread.sleep(20);
        } while (System.nanoTime() < deadline);
        fail("History did not display '" + text + "'");
    }

    private static String rendered(JTable table, int row, int column) {
        return ((JLabel) table.prepareRenderer(table.getCellRenderer(row, column), row, column)).getText();
    }

    private static void layout(Container root) {
        root.doLayout();
        for (Component child : root.getComponents()) {
            if (child instanceof Container) {
                layout((Container) child);
            }
        }
    }

    private static <T> T onEdt(Callable<T> operation) throws Exception {
        FutureTask<T> task = new FutureTask<>(operation);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static <T extends Component> List<T> components(Container root, Class<T> type) {
        List<T> matches = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) {
                matches.add(type.cast(child));
            }
            if (child instanceof Container) {
                matches.addAll(components((Container) child, type));
            }
        }
        return matches;
    }
}
