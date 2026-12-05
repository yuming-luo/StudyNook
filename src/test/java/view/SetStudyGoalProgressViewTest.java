package view;

import entity.GoalType;
import interface_adapter.set_study_goal.SetStudyGoalViewModel;
import interface_adapter.study_goal_progress.StudyGoalProgressState;
import interface_adapter.study_goal_progress.StudyGoalProgressViewModel;
import interface_adapter.study_streak.StudyStreakState;
import interface_adapter.study_streak.StudyStreakViewModel;
import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SetStudyGoalProgressViewTest {
    private SetStudyGoalView view;
    private final StudyGoalProgressViewModel progress = new StudyGoalProgressViewModel();
    private final StudyStreakViewModel streak = new StudyStreakViewModel();

    @Test
    void paintsSmallDailyAndWeeklyProgressAndIgnoresOtherGoalState() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view = new SetStudyGoalView(null, null, new SetStudyGoalViewModel());
            view.bindProgressViewModel(progress);
            view.bindStreakViewModel(streak);
            publish(GoalType.DAILY, 0.2, 500);
            streak.setState(new StudyStreakState(1, 1));
        });

        SwingUtilities.invokeAndWait(() -> {
            assertVisibleProgress("0.2%");
            assertTrue(labels().contains("Current streak: 1 day"));
            assertTrue(labels().contains("Longest streak: 1 day"));
            components(view, JComboBox.class).get(0).setSelectedItem(GoalType.WEEKLY);
            publish(GoalType.WEEKLY, 0.4, 250);
            publish(GoalType.DAILY, 100.0, 1);
        });

        SwingUtilities.invokeAndWait(() -> assertVisibleProgress("0.4%"));
    }

    private void publish(GoalType type, double percentage, int target) {
        progress.setState(new StudyGoalProgressState(type, true, target, 1, percentage, false, ""));
        progress.firePropertyChanged();
    }

    private void assertVisibleProgress(String percentage) {
        assertTrue(labels().contains(percentage));
        JProgressBar bar = components(view, JProgressBar.class).get(0);
        bar.setSize(300, 24);
        BufferedImage image = new BufferedImage(300, 24, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            bar.paint(graphics);
        }
        finally {
            graphics.dispose();
        }
        assertEquals(bar.getForeground().getRGB(), image.getRGB(2, 12));
        assertEquals(bar.getBackground().getRGB(), image.getRGB(150, 12));
    }

    private List<String> labels() {
        List<String> labels = new ArrayList<>();
        components(view, JLabel.class).forEach(label -> labels.add(label.getText()));
        return labels;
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
