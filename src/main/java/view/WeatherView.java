package view;

import java.io.File;
import java.util.concurrent.CompletableFuture;

import entity.Weather;
import interface_adapter.weather_environment.*;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.util.Duration;

public class WeatherView extends StackPane implements WeatherViewModelListener{
    private final WeatherViewModel weatherViewModel;

    private final TextField cityInputField = new TextField();
    private final Label cityErrorField = new Label();
    private final Button select = new Button("Select");
    private final Region background = new Region();

    private WeatherController weatherController = null;

    private String weatherImage = "default.jpg";

    private String selectedCity = null;

    private final double REFRESH_TIME = 10;

    // timer that performs refreshWeather every REFRESH_TIME mins
    private final Timeline refreshTimeline = new Timeline(
            new KeyFrame(Duration.minutes(REFRESH_TIME), event -> refreshWeather()));

    public WeatherView(WeatherViewModel weatherViewModel) {
        this.weatherViewModel = weatherViewModel;
        this.weatherViewModel.addListener(this);

        refreshTimeline.setCycleCount(Timeline.INDEFINITE); // start timer

        this.setPrefSize(400, 400);
        setBackgroundImage(weatherImage);

        // Foreground components
        cityInputField.setPrefColumnCount(10);
        cityInputField.setPromptText("City");
        cityInputField.setStyle("-fx-font-size: 12px;");
        select.setStyle("-fx-font-size: 12px;");

        cityErrorField.setStyle("-fx-text-fill: #ff6b6b; -fx-font-size: 11px;");
        cityErrorField.setWrapText(true);
        cityErrorField.setMaxWidth(200);
        cityErrorField.managedProperty().bind(cityErrorField.textProperty().isNotEmpty());
        cityErrorField.visibleProperty().bind(cityErrorField.textProperty().isNotEmpty());

        final HBox cityRow = new HBox(6, cityInputField, select);
        cityRow.setAlignment(Pos.CENTER_RIGHT);

        final VBox controls = new VBox(4, cityRow, cityErrorField);
        controls.setAlignment(Pos.BOTTOM_RIGHT);
        controls.setPadding(new Insets(6));
        controls.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        controls.setStyle("-fx-background-color: rgba(255,255,255,0.6); -fx-background-radius: 10;");

        StackPane.setAlignment(controls, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(controls, new Insets(10));

        cityInputField.textProperty().addListener((obs, oldText, newText) -> {
            final WeatherState currentState = weatherViewModel.getState();
            currentState.setCity(newText);
            weatherViewModel.setState(currentState);
        });

        // Execute Controller on button click and set background
        select.setOnAction( evt -> {
                        if (evt.getSource().equals(select)) {
                            refreshWeather();
                            refreshTimeline.playFromStart(); // reset 10-min countdown
                        }
                }
        );

        getChildren().addAll(background, controls);

    }

    private void setBackgroundImage(String imageName) {
        final Image image = new Image(new File("images/" + imageName).toURI().toString());
        final BackgroundSize cover = new BackgroundSize(100, 100, true, true, false, true);
        background.setBackground(new Background(new BackgroundImage(
                image, BackgroundRepeat.NO_REPEAT, BackgroundRepeat.NO_REPEAT,
                BackgroundPosition.CENTER, cover)));
    }

    @Override
    public void stateChanged() {
        Platform.runLater(() -> {
            setFields(weatherViewModel.getState());
            cityErrorField.setText(weatherViewModel.getState().getWeatherError());
        });
    }

    private void setFields(WeatherState state) {
        cityInputField.setText(state.getCity());
    }

    public void setWeatherController(WeatherController weatherController) {
        this.weatherController = weatherController;
    }

    /** change image to match weather in current state */
    private void refreshWeather() {
        final WeatherState currentState = weatherViewModel.getState();

        weatherController.execute(currentState.getCity());
        Weather weather = currentState.getWeather();
        if (weather != null) {
            weatherImage = weather.getImage();
            System.out.println(weatherImage);
            setBackgroundImage(weatherImage);
        }
    }
}
