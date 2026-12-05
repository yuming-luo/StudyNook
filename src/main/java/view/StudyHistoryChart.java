
package view;

import javafx.geometry.Insets;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import use_case.view_study_history.StudyHistoryEntry;
import java.util.TreeSet;

public class StudyHistoryChart extends VBox {

    private List<StudyHistoryEntry> entries = List.of();

    private final ComboBox<String> periodFilter = new ComboBox<>();
    private final ComboBox<String> drinkFilter = new ComboBox<>();
    private final DatePicker startDate = new DatePicker();
    private final DatePicker endDate = new DatePicker();

    private BarChart<String, Number> chart;
    private Label summaryLabel;

    public StudyHistoryChart() {
        super(12);

        // Time grouping filter
        periodFilter.getItems().addAll(
                "Day", "Week", "Month", "Year");
        periodFilter.setValue("Day");

        // Drink filter
        drinkFilter.getItems().addAll(
                "All", "Coffee", "Tea", "Water");
        drinkFilter.setValue("All");

        // Date filters
        startDate.setPromptText("Start date");
        endDate.setPromptText("End date");

        HBox filters = new HBox(
                12,
                new Label("Group by:"), periodFilter,
                new Label("Drink:"), drinkFilter,
                new Label("From:"), startDate,
                new Label("To:"), endDate
        );

        filters.setAlignment(
                javafx.geometry.Pos.CENTER_LEFT);

        // Chart axes
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Time Period");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Study Minutes");
        yAxis.setForceZeroInRange(true);

        // Bar chart
        chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Study History");
        chart.setLegendVisible(false);
        chart.setAnimated(false);

        // Summary text
        summaryLabel = new Label();

        // Refresh chart when filters change
        periodFilter.setOnAction(event -> updateChart());
        drinkFilter.setOnAction(event -> updateChart());
        startDate.setOnAction(event -> updateChart());
        endDate.setOnAction(event -> updateChart());

        setPadding(new Insets(12));
        getChildren().addAll(filters, chart, summaryLabel);
        VBox.setVgrow(chart, javafx.scene.layout.Priority.ALWAYS);

        updateChart();
    }

    public void setEntries(List<StudyHistoryEntry> entries) {
        this.entries = List.copyOf(entries);

        String selectedDrink = drinkFilter.getValue();
        TreeSet<String> drinks = new TreeSet<>();
        for (StudyHistoryEntry entry : entries) {
            drinks.add(drinkName(entry));
        }

        drinkFilter.getItems().setAll("All");
        drinkFilter.getItems().addAll(drinks);
        drinkFilter.setValue(
                selectedDrink != null && drinks.contains(selectedDrink) ? selectedDrink : "All");

        updateChart();
    }

    private String drinkName(StudyHistoryEntry entry) {
        String drink = entry.getDrink();
        return drink == null || drink.isBlank() ? "No drink" : drink;
    }

    private void updateChart() {
        Map<String, Long> totals = new TreeMap<>();
        LocalDate from = startDate.getValue();
        LocalDate to = endDate.getValue();
        String drink = drinkFilter.getValue();
        long totalSeconds = 0;
        int sessionCount = 0;

        for (StudyHistoryEntry entry : entries) {
            LocalDate date = entry.getStartTime().toLocalDate();
            if ((from != null && date.isBefore(from)) || (to != null && date.isAfter(to))) {
                continue;
            }
            if (drink != null && !drink.equals("All") && !drink.equals(drinkName(entry))) {
                continue;
            }

            long seconds = entry.getActiveSeconds();
            totals.merge(getPeriodKey(date, periodFilter.getValue()), seconds, Long::sum);
            totalSeconds += seconds;
            sessionCount++;
        }

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        totals.forEach((period, seconds) ->
                series.getData().add(new XYChart.Data<>(period, seconds / 60.0)));
        chart.getData().setAll(List.of(series));

        summaryLabel.setText(String.format(
                "Total Study Time: %.2f min | Completed Sessions: %d",
                totalSeconds / 60.0, sessionCount));
    }

    private String getPeriodKey(LocalDate date, String period) {

        switch (period) {

            case "Week":
                WeekFields weeks = WeekFields.ISO;

                int weekYear = date.get(
                        weeks.weekBasedYear());

                int week = date.get(
                        weeks.weekOfWeekBasedYear());

                return String.format(
                        "%04d-W%02d",
                        weekYear,
                        week
                );

            case "Month":
                return YearMonth.from(date).toString();

            case "Year":
                return String.valueOf(date.getYear());

            default:
                return date.toString();
        }
    }
}
