package view;

import api.WeatherData;
import interface_adapter.weather_environment.WeatherController;
import interface_adapter.weather_environment.WeatherPresenter;
import interface_adapter.weather_environment.WeatherViewModel;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import use_case.weather_environment.WeatherDataInterface;
import use_case.weather_environment.WeatherInputBoundary;
import use_case.weather_environment.WeatherInteractor;
import use_case.weather_environment.WeatherOutputBoundary;

public class WeatherViewDemo {
    public static class WeatherDemo extends Application {
        @Override
        public void start(Stage stage) {
            WeatherViewModel weatherViewModel = new WeatherViewModel();
            WeatherDataInterface weatherData = new WeatherData();
            WeatherOutputBoundary weatherPresenter = new WeatherPresenter(weatherViewModel);
            WeatherInputBoundary weatherInteractor = new WeatherInteractor(weatherData, weatherPresenter);
            WeatherController weatherController = new WeatherController(weatherInteractor);

            WeatherView weatherView = new WeatherView(weatherViewModel);
            weatherView.setWeatherController(weatherController);

            stage.setTitle("Weather Example");
            stage.setScene(new Scene(weatherView));
            stage.show();
        }
    }

    public static void main(String[] args) {
        Application.launch(WeatherViewDemo.WeatherDemo.class, args);
    }

}