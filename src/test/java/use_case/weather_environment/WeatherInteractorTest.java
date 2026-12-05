package use_case.weather_environment;

import entity.Weather;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WeatherInteractorTest {

    private static Weather sampleWeather() {
        return new Weather(1000, "Sunny", 1, "default.jpg");
    }

    @Test
    void successTest() {
        final Weather expected = sampleWeather();
        final WeatherDataInterface data = city -> expected;

        final WeatherOutputBoundary presenter = new WeatherOutputBoundary() {
            @Override
            public void prepareSuccessView(WeatherOutputData outputData) {
                assertSame(expected, outputData.getWeather());
            }

            @Override
            public void prepareFailView(String error) {
                fail("Failure view is unexpected.");
            }
        };

        new WeatherInteractor(data, presenter).execute(new WeatherInputData("Toronto"));
    }

    @Test
    void failureWhenWeatherIsNullTest() {
        final WeatherDataInterface data = city -> null;

        final WeatherOutputBoundary presenter = new WeatherOutputBoundary() {
            @Override
            public void prepareSuccessView(WeatherOutputData outputData) {
                fail("Success view is unexpected.");
            }

            @Override
            public void prepareFailView(String error) {
                assertEquals("Failed to get weather", error);
            }
        };

        new WeatherInteractor(data, presenter).execute(new WeatherInputData("Nowhere"));
    }

    @Test
    void cityIsPassedToDataLayerTest() {
        final String[] receivedCity = new String[1];
        final WeatherDataInterface data = city -> {
            receivedCity[0] = city;
            return sampleWeather();
        };

        final WeatherOutputBoundary presenter = new WeatherOutputBoundary() {
            @Override
            public void prepareSuccessView(WeatherOutputData outputData) { }

            @Override
            public void prepareFailView(String error) { }
        };

        new WeatherInteractor(data, presenter).execute(new WeatherInputData("Toronto"));

        assertEquals("Toronto", receivedCity[0]);
    }

    @Test
    void successAndFailureAreMutuallyExclusiveTest() {
        final int[] calls = {0, 0}; // {success, fail}
        final WeatherOutputBoundary presenter = new WeatherOutputBoundary() {
            @Override
            public void prepareSuccessView(WeatherOutputData outputData) {
                calls[0]++;
            }

            @Override
            public void prepareFailView(String error) {
                calls[1]++;
            }
        };

        new WeatherInteractor(city -> sampleWeather(), presenter).execute(new WeatherInputData("A"));
        assertArrayEquals(new int[]{1, 0}, calls);

        calls[0] = 0;
        new WeatherInteractor(city -> null, presenter).execute(new WeatherInputData("B"));
        assertArrayEquals(new int[]{0, 1}, calls);
    }
}