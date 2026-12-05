package use_case.delete_study_goal;

import entity.GoalType;

import java.time.LocalDate;

import use_case.study_streak.DailyGoalTargetHistoryDataAccessInterface;
import use_case.study_streak.StudyStorageException;

/**
 * Interactor for deleting a study goal.
 */
public class DeleteStudyGoalInteractor
        implements DeleteStudyGoalInputBoundary {

    private final DeleteStudyGoalDataAccessInterface dataAccess;
    private final DeleteStudyGoalOutputBoundary outputBoundary;
    private final DailyGoalTargetHistoryDataAccessInterface targetHistoryDao;

    /**
     * Existing constructor retained for compatibility
     * with current Study Goal tests.
     */
    public DeleteStudyGoalInteractor(
            DeleteStudyGoalDataAccessInterface dataAccess,
            DeleteStudyGoalOutputBoundary outputBoundary) {

        this(dataAccess, outputBoundary, null);
    }

    /**
     * Constructor that also supports daily target history.
     */
    public DeleteStudyGoalInteractor(
            DeleteStudyGoalDataAccessInterface dataAccess,
            DeleteStudyGoalOutputBoundary outputBoundary,
            DailyGoalTargetHistoryDataAccessInterface targetHistoryDao) {

        this.dataAccess = dataAccess;
        this.outputBoundary = outputBoundary;
        this.targetHistoryDao = targetHistoryDao;
    }

    @Override
    public void execute(DeleteStudyGoalInputData inputData) {
        if (inputData == null || inputData.getGoalType() == null) {
            outputBoundary.prepareFailView(
                    "Please select a goal type.");
        }
        else {
            try {
                GoalType goalType = inputData.getGoalType();

                if (dataAccess.getGoal(goalType) == null) {
                    outputBoundary.prepareFailView(
                            goalType + " goal does not exist.");
                }
                else {
                    dataAccess.deleteGoal(goalType);

                    // Record deletion of a DAILY goal only.
                    if (goalType == GoalType.DAILY
                            && targetHistoryDao != null) {

                        targetHistoryDao.recordTargetChange(
                                LocalDate.now(),
                                null);
                    }

                    DeleteStudyGoalOutputData outputData =
                            new DeleteStudyGoalOutputData(goalType);

                    outputBoundary.prepareSuccessView(outputData);
                }
            }
            catch (StudyStorageException error) {
                outputBoundary.prepareFailView(error.getMessage());
            }
        }
    }
}
