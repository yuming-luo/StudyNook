package view;

import entity.GoalType;
import interface_adapter.set_study_goal.SetStudyGoalController;
import interface_adapter.set_study_goal.SetStudyGoalState;
import interface_adapter.set_study_goal.SetStudyGoalViewModel;
import interface_adapter.delete_study_goal.DeleteStudyGoalController;
import interface_adapter.study_streak.StudyStreakState;
import interface_adapter.study_streak.StudyStreakViewModel;
import interface_adapter.study_streak.StudyStreakController;

import java.awt.Color;
import java.awt.FlowLayout;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import javax.swing.BoxLayout;
import javax.swing.JProgressBar;
import javax.swing.plaf.basic.BasicProgressBarUI;

import interface_adapter.study_goal_progress.StudyGoalProgressState;
import interface_adapter.study_goal_progress.StudyGoalProgressViewModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.util.function.BooleanSupplier;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.ExecutionException;

import interface_adapter.study_goal_progress.StudyGoalProgressController;
import java.time.LocalDate;

import java.awt.Component;
import java.awt.Dimension;
import javax.swing.BorderFactory;

/**
 * View for setting daily or weekly study goals.
 */
public class SetStudyGoalView extends JPanel
        implements PropertyChangeListener {

    private final SetStudyGoalController controller;
    private final SetStudyGoalViewModel viewModel;
    private final DeleteStudyGoalController deleteController;

    private final JComboBox<GoalType> goalTypeBox =
            new JComboBox<>(GoalType.values());

    private final JTextField minutesField = new JTextField(8);
    private final JLabel messageLabel = new JLabel(" ");

    private final JLabel progressDetailsLabel =
            new JLabel("Study progress not loaded.");

    private final JLabel progressPercentageLabel =
            new JLabel("Not loaded");

    private static final int PROGRESS_SCALE = 10;
    private final JProgressBar progressBar = new JProgressBar(0, 100 * PROGRESS_SCALE);

    private final JLabel progressMessageLabel =
            new JLabel(" ");

    // Study streak information.
    private final JLabel currentStreakLabel =
            new JLabel("Current streak: Not loaded");

    private final JLabel longestStreakLabel =
            new JLabel("Longest streak: Not loaded");

    // Study streak achievements.
    private final JLabel threeDayAchievementLabel =
            new JLabel("Getting Started (3 days): Locked");

    private final JLabel sevenDayAchievementLabel =
            new JLabel("Consistency Star (7 days): Locked");

    private final JLabel thirtyDayAchievementLabel =
            new JLabel("Study Champion (30 days): Locked");

    private final JLabel sixMonthAchievementLabel =
            new JLabel("Study Legend (180 days): Locked");

    private final JLabel oneYearAchievementLabel =
            new JLabel("Study Master (365 days): Locked");

    private StudyGoalProgressController progressController;
    private StudyStreakController streakController;
    private final boolean backgroundRequests;
    private final Queue<Runnable> requests = new ArrayDeque<>();
    private boolean requestRunning;

    private final BooleanSupplier studySessionActive;

    public SetStudyGoalView(SetStudyGoalController controller,
                            DeleteStudyGoalController deleteController,
                            SetStudyGoalViewModel viewModel) {
        this(controller, deleteController, viewModel, false);
    }

    public SetStudyGoalView(SetStudyGoalController controller, DeleteStudyGoalController deleteController,
                            SetStudyGoalViewModel viewModel, boolean backgroundRequests) {
        this(controller, deleteController, viewModel, backgroundRequests, () -> true);
    }

    public SetStudyGoalView(SetStudyGoalController controller, DeleteStudyGoalController deleteController,
                            SetStudyGoalViewModel viewModel, boolean backgroundRequests,
                            BooleanSupplier studySessionActive) {
        this.studySessionActive = studySessionActive;
        this.backgroundRequests = backgroundRequests;
        this.controller = controller;
        this.deleteController = deleteController;
        this.viewModel = viewModel;


        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));

// First row: goal settings and buttons.
        JPanel controlsPanel = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 10, 8));

        controlsPanel.add(new JLabel("Goal type:"));
        controlsPanel.add(goalTypeBox);

        controlsPanel.add(new JLabel("Target minutes:"));
        controlsPanel.add(minutesField);

        JButton saveButton = new JButton("Save Goal");
        controlsPanel.add(saveButton);

        JButton deleteButton = new JButton("Delete Goal");
        controlsPanel.add(deleteButton);

        controlsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        controlsPanel.setMaximumSize(new Dimension(
                Integer.MAX_VALUE,
                controlsPanel.getPreferredSize().height));

        add(controlsPanel);

        // Second row: Save/Delete result message.
        messageLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(messageLabel);


        JPanel progressPanel = new JPanel();
        progressPanel.setLayout(
                new BoxLayout(progressPanel, BoxLayout.Y_AXIS));

        progressPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        progressPanel.setBorder(
                BorderFactory.createEmptyBorder(15, 0, 0, 0));

        progressBar.setPreferredSize(new Dimension(300, 24));
        progressBar.setMaximumSize(new Dimension(300, 24));
        progressBar.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Use the StudyNook palette even when Swing is embedded in a JavaFX SwingNode.
        progressBar.setUI(new BasicProgressBarUI());
        progressBar.setForeground(new Color(0x40513B));
        progressBar.setBackground(new Color(0xDCE5CC));
        progressBar.setOpaque(true);
        progressBar.setBorder(BorderFactory.createLineBorder(new Color(0x708668)));
        progressBar.setStringPainted(false);

        progressPanel.add(new JLabel("Study Goal Progress"));
        progressPanel.add(progressDetailsLabel);
        progressPanel.add(progressPercentageLabel);
        progressPanel.add(progressBar);
        progressPanel.add(progressMessageLabel);

        add(progressPanel);

        // Study streaks and achievements section.
        JPanel streakPanel = new JPanel();
        streakPanel.setLayout(
                new BoxLayout(streakPanel, BoxLayout.Y_AXIS));

        streakPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        streakPanel.setBorder(
                BorderFactory.createEmptyBorder(20, 0, 0, 0));

        JLabel streakHeading = new JLabel("Study Streaks");
        streakHeading.setAlignmentX(Component.LEFT_ALIGNMENT);
        streakPanel.add(streakHeading);

        currentStreakLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        longestStreakLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        streakPanel.add(currentStreakLabel);
        streakPanel.add(longestStreakLabel);

        JLabel achievementHeading = new JLabel("Achievements");
        achievementHeading.setAlignmentX(Component.LEFT_ALIGNMENT);
        streakPanel.add(achievementHeading);

        threeDayAchievementLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        sevenDayAchievementLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        thirtyDayAchievementLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        sixMonthAchievementLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        oneYearAchievementLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        streakPanel.add(threeDayAchievementLabel);
        streakPanel.add(sevenDayAchievementLabel);
        streakPanel.add(thirtyDayAchievementLabel);
        streakPanel.add(sixMonthAchievementLabel);
        streakPanel.add(oneYearAchievementLabel);

        streakPanel.setMaximumSize(new Dimension(
                Integer.MAX_VALUE,
                streakPanel.getPreferredSize().height));

        add(streakPanel);

        saveButton.addActionListener(event -> {
            try {
                int minutes = Integer.parseInt(
                        minutesField.getText().trim());

                GoalType goalType =
                        (GoalType) goalTypeBox.getSelectedItem();

                runStudyRequest(() -> controller.execute(goalType, minutes));
            }
            catch (NumberFormatException error) {
                messageLabel.setText("Please enter numbers.");
            }
        });

        deleteButton.addActionListener(event -> {
            GoalType goalType =
                    (GoalType) goalTypeBox.getSelectedItem();

            runStudyRequest(() -> deleteController.execute(goalType));
        });

        viewModel.addPropertyChangeListener(this);
    }



    @Override
    public void propertyChange(PropertyChangeEvent event) {
        SetStudyGoalState state = viewModel.getState();
        if (backgroundRequests && !SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> renderGoalState(state));
        }
        else {
            renderGoalState(state);
        }
    }

    private void renderGoalState(SetStudyGoalState state) {
        if (!studySessionActive.getAsBoolean()) {
            return;
        }

        if (!state.getError().isEmpty()) {
            messageLabel.setText(state.getError());
        }
        else {
            messageLabel.setText(state.getMessage());

            // Refresh progress after a successful save or delete.
            refreshProgress();

            // Recalculate streaks after a successful goal change.
            refreshStreak();
        }
    }

    /**
     * Updates the progress section using the latest progress state.
     *
     * @param state the progress information to display
     */
    private void updateProgressDisplay(StudyGoalProgressState state) {
        if (!studySessionActive.getAsBoolean()) {
            return;
        }
        if (state != null && state.getGoalType() != goalTypeBox.getSelectedItem()) {
            return;
        }
        if (state == null) {
            progressDetailsLabel.setText("Study progress not loaded.");
            progressBar.setValue(0);
            progressPercentageLabel.setText("Not loaded");
            progressMessageLabel.setText(" ");
            return;
        }

        if (!state.isGoalExists()) {
            minutesField.setText("");
            progressDetailsLabel.setText("No goal set.");
            progressBar.setValue(0);
            progressPercentageLabel.setText("0.0%");
            progressMessageLabel.setText(state.getMessage());
            return;
        }
        minutesField.setText(
                String.valueOf(state.getTargetMinutes()));

        progressDetailsLabel.setText(
                state.getCompletedMinutes() + " / "
                        + state.getTargetMinutes()
                        + (state.getTargetMinutes() == 1 ? " minute studied" : " minutes studied"));


        // Cap the displayed percentage between 0% and 100%.
        double displayPercentage = Math.min(100.0,
                Math.max(0.0, state.getProgressPercentage()));

        int scaledProgress = (int) Math.round(displayPercentage * PROGRESS_SCALE);
        // Keep a narrow fill visible at this bar's size for positive values below 1%.
        int minimumVisibleProgress = PROGRESS_SCALE;
        progressBar.setValue(displayPercentage > 0 ? Math.max(minimumVisibleProgress, scaledProgress) : 0);

        progressPercentageLabel.setText(
                String.format("%.1f%%", displayPercentage));

        // Update the status message too.
        progressMessageLabel.setText(state.getMessage());
    }

    private static String formatDays(int days) {
        return days + (days == 1 ? " day" : " days");
    }

    /**
     * Updates the Study Streak and Achievements section.
     *
     * @param state the calculated study streak state
     */
    private void updateStreakDisplay(StudyStreakState state) {
        if (!studySessionActive.getAsBoolean()) {
            return;
        }
        if (state == null) {
            currentStreakLabel.setText("Current streak: Not loaded");
            longestStreakLabel.setText("Longest streak: Not loaded");
            return;
        }

        currentStreakLabel.setText(
                "Current streak: " + formatDays(state.getCurrentStreak()));

        longestStreakLabel.setText(
                "Longest streak: " + formatDays(state.getLongestStreak()));

        threeDayAchievementLabel.setText(
                "Getting Started (3 days): "
                        + (state.isAchievementUnlocked(3)
                        ? "Unlocked" : "Locked"));

        sevenDayAchievementLabel.setText(
                "Consistency Star (7 days): "
                        + (state.isAchievementUnlocked(7)
                        ? "Unlocked" : "Locked"));

        thirtyDayAchievementLabel.setText(
                "Study Champion (30 days): "
                        + (state.isAchievementUnlocked(30)
                        ? "Unlocked" : "Locked"));

        sixMonthAchievementLabel.setText(
                "Study Legend (180 days): "
                        + (state.isAchievementUnlocked(180)
                        ? "Unlocked" : "Locked"));

        oneYearAchievementLabel.setText(
                "Study Master (365 days): "
                        + (state.isAchievementUnlocked(365)
                        ? "Unlocked" : "Locked"));
    }

    /**
     * Connects the Study Streak ViewModel to this Swing view.
     *
     * @param streakViewModel the study streak view model
     */
    public void bindStreakViewModel(
            StudyStreakViewModel streakViewModel) {

        if (streakViewModel == null) {
            throw new IllegalArgumentException(
                    "Study streak view model cannot be null");
        }

        // Update the GUI whenever the streak state changes.
        streakViewModel.addPropertyChangeListener(event -> {
            if ("state".equals(event.getPropertyName())) {
                StudyStreakState state = streakViewModel.getState();

                SwingUtilities.invokeLater(
                        () -> updateStreakDisplay(state));
            }
        });

        // Display any streak information already available.
        SwingUtilities.invokeLater(
                () -> updateStreakDisplay(streakViewModel.getState()));
    }

    /**
     * Connects the Study Streak Controller to this view.
     *
     * @param streakController the controller for retrieving streaks
     */
    public void bindStreakController(
            StudyStreakController streakController) {

        if (streakController == null) {
            throw new IllegalArgumentException(
                    "Study streak controller cannot be null");
        }

        this.streakController = streakController;

        // Load streak information when the view is initialized.
        refreshStreak();
    }

    /**
     * Requests the latest study streak information.
     */
    private void refreshStreak() {
        if (streakController == null) {
            return;
        }

        runStudyRequest(() -> streakController.execute(LocalDate.now()));
    }

    /**
     * Connects the progress view model to this Swing view.
     *
     * @param progressViewModel the progress view model
     */
    public void bindProgressViewModel(
            StudyGoalProgressViewModel progressViewModel) {

        if (progressViewModel == null) {
            throw new IllegalArgumentException(
                    "Progress view model cannot be null");
        }

        progressViewModel.addPropertyChangeListener(event -> {
            if ("state".equals(event.getPropertyName())) {
                StudyGoalProgressState state =
                        progressViewModel.getState();

                SwingUtilities.invokeLater(
                        () -> updateProgressDisplay(state));
            }
        });

        // Display any progress information already available.
        SwingUtilities.invokeLater(
                () -> updateProgressDisplay(progressViewModel.getState()));
    }

    /**
     * Connects the progress controller to this view.
     *
     * @param progressController the controller for retrieving progress
     */
    public void bindProgressController(
            StudyGoalProgressController progressController) {

        if (progressController == null) {
            throw new IllegalArgumentException(
                    "Progress controller cannot be null");
        }

        this.progressController = progressController;

        // Refresh when the user switches between DAILY and WEEKLY.

        goalTypeBox.addActionListener(event -> {
            // Clear messages from the previously selected goal.
            messageLabel.setText(" ");

            updateProgressDisplay(null);
            refreshProgress();
        });

        // Load progress for the initially selected goal.
        refreshProgress();
    }

    /**
     * Requests the latest progress for the selected goal.
     */
    public void refreshSavedStudy() {
        refreshProgress();
        refreshStreak();
    }

    private void runStudyRequest(Runnable operation) {
        if (!studySessionActive.getAsBoolean()) {
            return;
        }
        if (!backgroundRequests) {
            operation.run();
            return;
        }
        requests.add(operation);
        if (!requestRunning) {
            runNextRequest();
        }
    }

    private void runNextRequest() {
        Runnable next = requests.poll();
        requestRunning = next != null;
        if (!requestRunning) {
            return;
        }
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                if (studySessionActive.getAsBoolean()) {
                    next.run();
                }
                return null;
            }

            @Override
            protected void done() {
                if (!studySessionActive.getAsBoolean()) {
                    requests.clear();
                    requestRunning = false;
                    return;
                }
                try {
                    get();
                }
                catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    messageLabel.setText("Study request interrupted.");
                }
                catch (ExecutionException error) {
                    messageLabel.setText("Could not load saved study data.");
                }
                finally {
                    runNextRequest();
                }
            }
        }.execute();
    }

    private void refreshProgress() {
        if (progressController == null) {
            return;
        }

        GoalType selectedGoalType =
                (GoalType) goalTypeBox.getSelectedItem();

        if (selectedGoalType != null) {
            runStudyRequest(() -> progressController.execute(selectedGoalType, LocalDate.now()));
        }
    }
}
