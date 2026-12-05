package use_case.focus_session;

public interface FocusSessionDataAccessInterface {

    void saveStudyTime(String sessionId, int elapsedSeconds);

}