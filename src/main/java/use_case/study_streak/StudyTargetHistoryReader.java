package use_case.study_streak;

import java.time.LocalDate;

/** Reads the effective daily target history used by the streak calculator. */
public interface StudyTargetHistoryReader {
    Integer getTargetForDate(LocalDate date);

    LocalDate getFirstRecordedDate();
}
