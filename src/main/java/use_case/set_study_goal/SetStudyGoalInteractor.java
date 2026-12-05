package use_case.set_study_goal;

import entity.GoalType;
import entity.StudyGoal;

import java.time.LocalDate;

import use_case.study_streak.DailyGoalTargetHistoryDataAccessInterface;
import use_case.study_streak.StudyStorageException;

/**
 * Interactor for the Set Study Goal use case.
 */
public class SetStudyGoalInteractor implements SetStudyGoalInputBoundary {

    private final SetStudyGoalDataAccessInterface dataAccess;
    private final SetStudyGoalOutputBoundary outputBoundary;
    private final DailyGoalTargetHistoryDataAccessInterface targetHistoryDao;

    /**
     * Existing constructor retained for compatibility
     * with current Study Goal tests.
     */
    public SetStudyGoalInteractor(
            SetStudyGoalDataAccessInterface dataAccess,
            SetStudyGoalOutputBoundary outputBoundary) {
        this(dataAccess, outputBoundary, null);
    }

    /**
     * Constructor that also supports daily target history.
     */
    public SetStudyGoalInteractor(
            SetStudyGoalDataAccessInterface dataAccess,
            SetStudyGoalOutputBoundary outputBoundary,
            DailyGoalTargetHistoryDataAccessInterface targetHistoryDao) {

        this.dataAccess = dataAccess;
        this.outputBoundary = outputBoundary;
        this.targetHistoryDao = targetHistoryDao;
    }

    @Override
    public void execute(SetStudyGoalInputData inputData) {

        if (inputData.getGoalType() == null) {
            outputBoundary.prepareFailView("Goal type cannot be null");
        }
        else if (inputData.getTargetMinutes() <= 0) {
            outputBoundary.prepareFailView(
                    "Target minutes must be positive");
        }
        else {
            try {
                boolean doesExist =
                        dataAccess.getGoal(inputData.getGoalType()) != null;

                StudyGoal goal = new StudyGoal(
                        inputData.getGoalType(),
                        inputData.getTargetMinutes());

                dataAccess.save(goal);

                // Record historical targets for DAILY goals only.
                if (goal.getGoalType() == GoalType.DAILY
                        && targetHistoryDao != null) {

                    targetHistoryDao.recordTargetChange(
                            LocalDate.now(),
                            goal.getTargetMinutes());
                }

                SetStudyGoalOutputData outputData =
                        new SetStudyGoalOutputData(
                                goal.getGoalType(),
                                goal.getTargetMinutes(),
                                doesExist);

                outputBoundary.prepareSuccessView(outputData);
            }
            catch (StudyStorageException error) {
                outputBoundary.prepareFailView(error.getMessage());
            }
        }
    }
}
