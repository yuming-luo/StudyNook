package view;

import interface_adapter.view_study_history.ViewStudyHistoryController;
import interface_adapter.view_study_history.ViewStudyHistoryViewModel;
import interface_adapter.view_study_history.ViewStudyHistoryViewModelListener;
import use_case.view_study_history.StudyHistoryEntry;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class ViewStudyHistoryPanel extends JPanel
        implements ViewStudyHistoryViewModelListener {

    private static final DateTimeFormatter DATE_DISPLAY =
            DateTimeFormatter.ofPattern("MMM d, uuuu, h:mm a", Locale.ENGLISH);

    private final ViewStudyHistoryViewModel viewModel;
    private final ViewStudyHistoryController controller;
    private final BooleanSupplier studySessionActive;

    private final JLabel sessionCountLabel = new JLabel();
    private final JLabel totalDurationLabel = new JLabel();
    private final JLabel status = new JLabel(" ");
    private LocalDate appliedStart;
    private LocalDate appliedEnd;
    private boolean loading;
    private boolean reload;
    private String dateError;
    private Consumer<List<StudyHistoryEntry>> onHistoryUpdated = entries -> {};

    private final JLabel emptyHistoryLabel =
            new JLabel("No study sessions found.", SwingConstants.CENTER);

    private final JTextField startDateField = new JTextField(10);
    private final JTextField endDateField = new JTextField(10);

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new String[]{"Date", "Drink", "Duration"}, 0) {
                @Override
                public Class<?> getColumnClass(int column) {
                    switch (column) {
                        case 0: return LocalDateTime.class;
                        case 2: return Long.class;
                        default: return String.class;
                    }
                }
            };

    public ViewStudyHistoryPanel(
            ViewStudyHistoryViewModel viewModel,
            ViewStudyHistoryController controller) {
        this(viewModel, controller, () -> true);
    }

    public ViewStudyHistoryPanel(ViewStudyHistoryViewModel viewModel, ViewStudyHistoryController controller,
                                 BooleanSupplier studySessionActive) {
        this.studySessionActive = studySessionActive;
        this.viewModel = viewModel;
        this.controller = controller;

        setLayout(new BorderLayout());
        add(createHeader(), BorderLayout.NORTH);
        add(createHistoryTable(), BorderLayout.CENTER);
        updateView();
    }

    private JPanel createHeader() {
        JPanel statsPanel = new JPanel(new GridLayout(3, 1));
        statsPanel.add(sessionCountLabel);
        statsPanel.add(totalDurationLabel);
        statsPanel.add(status);

        JButton refreshButton = new JButton("Refresh History");
        refreshButton.addActionListener(e -> applyDateFields());
        JButton filterButton = new JButton("Filter History");
        filterButton.addActionListener(e -> applyDateFields());

        // Use one row per date so the controls cannot wrap out of the header.
        JPanel filterPanel = new JPanel(new GridLayout(2, 2, 6, 4));
        JLabel startLabel = new JLabel("Start Date (yyyy-MM-dd):");
        startLabel.setLabelFor(startDateField);
        filterPanel.add(startLabel);
        filterPanel.add(startDateField);
        JLabel endLabel = new JLabel("End Date (yyyy-MM-dd):");
        endLabel.setLabelFor(endDateField);
        filterPanel.add(endLabel);
        filterPanel.add(endDateField);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(refreshButton);
        buttons.add(filterButton);

        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.add(statsPanel, BorderLayout.NORTH);
        headerPanel.add(filterPanel, BorderLayout.CENTER);
        headerPanel.add(buttons, BorderLayout.SOUTH);
        return headerPanel;
    }

    private JPanel createHistoryTable() {
        JTable table = new JTable(tableModel);
        DefaultTableCellRenderer headerRenderer = new DefaultTableCellRenderer();
        headerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        headerRenderer.setForeground(new Color(0x40513B));
        headerRenderer.setBackground(new Color(0xDCE5CC));
        table.getTableHeader().setDefaultRenderer(headerRenderer);
        table.setDefaultRenderer(LocalDateTime.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                setText(value == null ? "" : DATE_DISPLAY.format((LocalDateTime) value));
            }
        });
        table.setDefaultRenderer(Long.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                setText(value == null ? "" : formatDuration((Long) value));
            }
        });

        JPanel historyPanel = new JPanel(new BorderLayout());
        historyPanel.add(new JScrollPane(table), BorderLayout.CENTER);
        historyPanel.add(emptyHistoryLabel, BorderLayout.SOUTH);

        return historyPanel;
    }

    private void applyDateFields() {
        dateError = null;
        String start = startDateField.getText().trim();
        String end = endDateField.getText().trim();
        if (start.isEmpty() && end.isEmpty()) {
            appliedStart = null;
            appliedEnd = null;
            refreshSavedStudy();
            return;
        }

        try {
            LocalDate startDate = LocalDate.parse(start);
            LocalDate endDate = LocalDate.parse(end);
            if (startDate.isAfter(endDate)) {
                dateError = "Start date must not be after end date.";
                status.setText(dateError);
                return;
            }
            appliedStart = startDate;
            appliedEnd = endDate;
            refreshSavedStudy();
        }
        catch (DateTimeParseException exception) {
            dateError = "Enter both dates as yyyy-MM-dd or clear both fields.";
            status.setText(dateError);
        }
    }

    public void refreshSavedStudy() {
        if (!studySessionActive.getAsBoolean()) {
            return;
        }

        if (loading) {
            reload = true;
            return;
        }

        loading = true;
        LocalDate start = appliedStart;
        LocalDate end = appliedEnd;
        showLoadStatus("Loading study history…");

        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                if (!studySessionActive.getAsBoolean()) {
                    return null;
                }

                if (start == null) {
                    controller.execute();
                }
                else {
                    controller.execute(start, end);
                }
                return null;
            }

            @Override
            protected void done() {
                finishHistoryLoad(this);
            }
        };

        worker.execute();
    }

    private void finishHistoryLoad(SwingWorker<Void, Void> worker) {
        loading = false;
        if (!studySessionActive.getAsBoolean()) {
            return;
        }

        try {
            worker.get(); // Surface any exception from the background load.
            if (!reload) {
                updateView();
                showLoadStatus(" ");
            }
        }
        catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            showLoadStatus("Study history load interrupted.");
        }
        catch (ExecutionException error) {
            showLoadStatus("Could not load study history.");
        }

        if (reload) {
            reload = false;
            refreshSavedStudy();
        }
    }

    private void showLoadStatus(String message) {
        status.setText(dateError == null ? message : dateError);
    }

    private static String formatDuration(long seconds) {
        long minutes = seconds / 60;
        long remainder = seconds % 60;
        if (minutes == 0) {
            return remainder + " sec";
        }
        return remainder == 0 ? minutes + " min" : minutes + " min " + remainder + " sec";
    }

    private void updateView() {
        List<StudyHistoryEntry> entries = viewModel.getState().getEntries();

        sessionCountLabel.setText("Sessions: " + entries.size());

        long totalSeconds = entries.stream()
                .mapToLong(StudyHistoryEntry::getActiveSeconds)
                .sum();
        totalDurationLabel.setText("Total Study Time: " + formatDuration(totalSeconds));

        tableModel.setRowCount(0);
        emptyHistoryLabel.setVisible(entries.isEmpty());

        for (StudyHistoryEntry entry : entries) {
            tableModel.addRow(new Object[]{
                    entry.getStartTime(),
                    entry.getDrink(),
                    entry.getActiveSeconds()
            });
        }

        onHistoryUpdated.accept(List.copyOf(entries));
    }

    public void setOnHistoryUpdated(Consumer<List<StudyHistoryEntry>> onHistoryUpdated) {
        this.onHistoryUpdated = onHistoryUpdated;
    }

    public String getViewName() {
        return ViewStudyHistoryViewModel.VIEW_NAME;
    }

    @Override
    public void stateChanged() {
        SwingUtilities.invokeLater(() -> {
            if (studySessionActive.getAsBoolean()) {
                updateView();
            }
        });
    }
}
