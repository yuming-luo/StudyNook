package use_case.study_streak;

import java.util.Set;

/** Stores earned streak milestones independently of later streak changes. */
public interface StudyAchievementDataAccessInterface {
    void recordAchievements(Set<Integer> milestones);

    Set<Integer> getUnlockedAchievements();
}
