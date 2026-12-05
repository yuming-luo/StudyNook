# Checkstyle for Study Goal Progress

The opt-in Maven profile uses Maven Checkstyle Plugin 3.6.0 and Checkstyle 10.26.1 on Java 11. Nothing is bound to a build phase. Run the check from the project root when you want to audit this use case.

```sh
mvn -Pcheckstyle-study-goal-progress checkstyle:check
```

The profile names exactly ten production files in the POM: the StudyGoalProgress entity, five classes and interfaces in the Study Goal Progress use-case package, and four matching interface adapters. It does not scan tests, the shared view, or other features. Warnings count as violations. Maven writes the per-file XML report to `target/checkstyle-result.xml`.

## Course configuration

The rules and empty suppressions file come from the local CSC207 course notes at `c571dca` under `code/checkstyle`. The configuration retains all course checks and has no added suppressions. The [course NoteApplication example](https://github.com/CSC207-2025F-UofT/NoteApplication/blob/main/mystyle.xml) also uses four-space indentation and permits underscore package names.

| Rule setting | Course default | StudyNook |
|---|---:|---:|
| Indentation basic offset | 2 | 4 |
| Brace adjustment | 2 | 0 |
| Case indent | 2 | 4 |
| Array initializer indent | 2 | 4 |
| Throws and line-wrap indentation | 4 | 4 |
| Package name | Lowercase segments without underscores | Allows internal underscores in lowercase segments |

The indentation settings match the project's existing four-space blocks and aligned braces. The package-name adjustment preserves the existing `use_case.study_goal_progress` and `interface_adapter.study_goal_progress` names. The naming check remains enabled.

## Before and after

| Run | Findings |
|---|---:|
| Stock course rules on the original ten files | 212 |
| Customized rules on the same unedited files | 12 |
| Same customized rules and file list after cleanup | 0 |

The ten files at `a702bc4` matched the original audit snapshot byte for byte. Configuration accounted for **191 indentation** and **9 package-name** findings. Java edits fixed the remaining **6 import-order**, **2 brace-placement**, **3 missing constructor Javadoc**, and **1 Javadoc summary punctuation** findings.

To reproduce the baselines, export `a702bc4` outside the working tree, copy this issue's POM and `config/checkstyle` directory into that export, then run the scoped command. For the stock run, replace both rule files **in the export** with the unchanged course copies and rerun the same command. Keep the versions and source file list constant. For the final comparison, run the same customized check on the issue's source and capture the Maven result. The original and customized baseline runs intentionally report a style failure.

### Source cleanup examples

In `StudyGoalProgressController`, sort the imports into one group.

```diff
 import entity.GoalType;
-import use_case.study_goal_progress.StudyGoalProgressInputBoundary;
-
 import java.time.LocalDate;
+import use_case.study_goal_progress.StudyGoalProgressInputBoundary;
```

In `StudyGoalProgressPresenter`, put the closing brace and the following `else if` on the same line.

```diff
-        }
-        else if (outputData.isGoalMet()) {
+        } else if (outputData.isGoalMet()) {
```

The final run reported `You have 0 Checkstyle violations.` and `BUILD SUCCESS`. The full Java 11 JUnit suite passed 187 tests with zero failures, errors, or skips in an isolated build without the Checkstyle profile.
