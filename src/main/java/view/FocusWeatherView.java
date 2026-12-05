package view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

public class FocusWeatherView extends StackPane {

    private final FocusSessionView focusSessionView;
    private final WeatherView weatherView;

    public FocusWeatherView(FocusSessionView focusSessionView, WeatherView weatherView) {
        this.focusSessionView = focusSessionView;
        this.weatherView = weatherView;

        weatherView.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        focusSessionView.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        focusSessionView.setPadding(new Insets(24));
        focusSessionView.setStyle(
                "-fx-background-color: rgba(255,255,255,0.55);"
                        + "-fx-background-radius: 16;");
        StackPane.setAlignment(focusSessionView, Pos.CENTER);

        getChildren().addAll(weatherView, focusSessionView);
    }

}
