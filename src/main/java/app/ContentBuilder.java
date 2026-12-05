package app;

import api.WeatherData;
import interface_adapter.friends.FriendsController;
import interface_adapter.friends.FriendsPresenter;
import interface_adapter.friends.FriendsViewModel;
import use_case.friends.FriendsDataAccessInterface;
import use_case.friends.FriendsInteractor;
import view.FriendsView;
import interface_adapter.delete_study_goal.DeleteStudyGoalController;
import interface_adapter.delete_study_goal.DeleteStudyGoalPresenter;
import interface_adapter.set_study_goal.SetStudyGoalController;
import interface_adapter.set_study_goal.SetStudyGoalPresenter;
import interface_adapter.set_study_goal.SetStudyGoalViewModel;
import interface_adapter.view_study_history.ViewStudyHistoryController;
import interface_adapter.view_study_history.ViewStudyHistoryPresenter;
import interface_adapter.view_study_history.ViewStudyHistoryViewModel;
import interface_adapter.weather_environment.WeatherController;
import interface_adapter.weather_environment.WeatherPresenter;
import interface_adapter.weather_environment.WeatherViewModel;
import javafx.embed.swing.SwingNode;
import javafx.scene.Node;
import use_case.delete_study_goal.DeleteStudyGoalInteractor;
import use_case.set_study_goal.SetStudyGoalInteractor;
import use_case.set_study_goal.SetStudyGoalOutputBoundary;
import use_case.view_study_history.*;
import use_case.weather_environment.WeatherDataInterface;
import use_case.weather_environment.WeatherInputBoundary;
import use_case.weather_environment.WeatherInteractor;
import use_case.weather_environment.WeatherOutputBoundary;
import view.*;

import interface_adapter.google_calendar.CalendarController;
import interface_adapter.google_calendar.CalendarPresenter;
import interface_adapter.google_calendar.CalendarViewModel;
import use_case.google_calendar.CalendarEventDataAccessInterface;
import use_case.google_calendar.CalendarInteractor;
import use_case.google_calendar.CalendarConnectionAccess;
import java.util.function.BooleanSupplier;
import view.CalendarView;
import java.time.ZoneId;

import data_access.SupabaseStudyDataAccessObject;


import interface_adapter.study_streak.StudyStreakController;
import interface_adapter.study_streak.StudyStreakPresenter;
import interface_adapter.study_streak.StudyStreakViewModel;

import use_case.study_streak.StudyStreakCalculator;
import use_case.study_streak.PersistedStudyStreakInteractor;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;
import use_case.playback.PlaybackDataAccess;

import interface_adapter.study_goal_progress.StudyGoalProgressController;
import interface_adapter.study_goal_progress.StudyGoalProgressPresenter;
import interface_adapter.study_goal_progress.StudyGoalProgressViewModel;

import use_case.study_goal_progress.StudyGoalMinutesCalculator;
import use_case.study_goal_progress.StudyGoalProgressInteractor;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;

import javafx.geometry.Pos;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import interface_adapter.focus_session.FocusSessionController;
import interface_adapter.focus_session.FocusSessionPresenter;
import interface_adapter.focus_session.FocusSessionViewModel;
import use_case.focus_session.FocusSessionInteractor;

import javafx.application.Platform;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import view.StudyHistoryChart;


public class ContentBuilder {
    private final SupabaseStudyDataAccessObject studyGoalDao;
    private final StudySessionDataAccessInterface studySessionDao;


    private final ContentPane content;
    private final ArrayList<NavItem> navItems = new ArrayList<>();
    private final BooleanSupplier studySessionActive;
    private SetStudyGoalView studyGoalView;
    private ViewStudyHistoryPanel historyView;
    private FocusSessionSaveQueue focusSaves;
    private PlaybackSharing playbackSharing;
    private ExecutorService playbackWrites;
    private ExecutorService playbackReads;
    private Timeline friendPlaybackPoll;


    public ContentBuilder(
            ContentPane content,
            SupabaseStudyDataAccessObject studyGoalDao,
            StudySessionDataAccessInterface sessionDao, BooleanSupplier studySessionActive) {
        this.content = content;
        this.studyGoalDao = studyGoalDao;
        this.studySessionDao = sessionDao;
        this.studySessionActive = studySessionActive;
    }

    public ArrayList<NavItem> getNavItems() {
        return navItems;
    }

    private void register(String label, String viewName, Node node) {
        content.addView(viewName, node);
        navItems.add(new NavItem(label, viewName));
    }

    public ContentBuilder addStudyGoalView() {
        SwingNode node = new SwingNode();
        SwingUtilities.invokeLater(() -> {
            studyGoalView = buildStudyGoalView();
            node.setContent(studyGoalView);
        });
        StackPane.setAlignment(node, Pos.TOP_LEFT);
        register("Study Goal", SetStudyGoalViewModel.VIEW_NAME, node);
        return this;
    }

    private SetStudyGoalView buildStudyGoalView() {
        SetStudyGoalViewModel studyGoalViewModel = new SetStudyGoalViewModel();
        SetStudyGoalOutputBoundary presenter = new SetStudyGoalPresenter(studyGoalViewModel);
        SetStudyGoalInteractor interactor =
                new SetStudyGoalInteractor(
                        studyGoalDao,
                        presenter);
        SetStudyGoalController controller = new SetStudyGoalController(interactor);

        // Delete Study Goal components.
        DeleteStudyGoalPresenter deletePresenter = new DeleteStudyGoalPresenter(studyGoalViewModel);
        DeleteStudyGoalInteractor deleteInteractor =
                new DeleteStudyGoalInteractor(
                        studyGoalDao,
                        deletePresenter);
        DeleteStudyGoalController deleteController = new DeleteStudyGoalController(deleteInteractor);

        SetStudyGoalView view = new SetStudyGoalView(controller, deleteController, studyGoalViewModel, true, studySessionActive);

        // Study Goal Progress components.
        StudyGoalProgressViewModel progressViewModel =
                new StudyGoalProgressViewModel();

        StudyGoalProgressPresenter progressPresenter =
                new StudyGoalProgressPresenter(progressViewModel);

        StudyGoalMinutesCalculator minutesCalculator =
                new StudyGoalMinutesCalculator(studySessionDao);

        StudyGoalProgressInteractor progressInteractor =
                new StudyGoalProgressInteractor(
                        studyGoalDao,
                        minutesCalculator,
                        progressPresenter);

        StudyGoalProgressController progressController =
                new StudyGoalProgressController(progressInteractor);

        // Connect progress components to the existing Swing view.
        view.bindProgressViewModel(progressViewModel);
        view.bindProgressController(progressController);

        // Study Streak components.
        StudyStreakViewModel streakViewModel =
                new StudyStreakViewModel();

        StudyStreakPresenter streakPresenter =
                new StudyStreakPresenter(streakViewModel);

        StudyStreakCalculator streakCalculator =
                new StudyStreakCalculator();


        PersistedStudyStreakInteractor streakInteractor =
                new PersistedStudyStreakInteractor(studyGoalDao, streakCalculator, streakPresenter);

        StudyStreakController streakController =
                new StudyStreakController(streakInteractor);

        // Connect streak components to the existing Swing view.
        view.bindStreakViewModel(streakViewModel);
        view.bindStreakController(streakController);

        return view;
    }

    public ContentBuilder addCalendarView(
            String userId,
            CalendarEventDataAccessInterface calendarDao,
            CalendarConnectionAccess connection, BooleanSupplier sessionActive) {

        ZoneId zone = ZoneId.systemDefault();
        CalendarViewModel viewModel = new CalendarViewModel();
        CalendarPresenter presenter = new CalendarPresenter(viewModel);

        CalendarController controller = new CalendarController(
                new CalendarInteractor(userId, zone, calendarDao, presenter, connection));

        SwingNode node = new SwingNode();
        StackPane viewport = new StackPane(node);
        viewport.setMinSize(0, 0);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(viewport.widthProperty());
        clip.heightProperty().bind(viewport.heightProperty());
        viewport.setClip(clip);

        SwingUtilities.invokeLater(() -> {
            JScrollPane scroll = new JScrollPane(new CalendarView(controller, viewModel, zone, sessionActive));
            scroll.setBorder(BorderFactory.createEmptyBorder());
            scroll.setMinimumSize(new Dimension(0, 0));
            node.setContent(scroll);
        });

        register("Calendar", CalendarViewModel.VIEW_NAME, viewport);

        return this;
    }

    public ContentBuilder addFriendsView(String username, FriendsDataAccessInterface dataAccess,
                                         BooleanSupplier sessionActive) {
        FriendsViewModel viewModel = new FriendsViewModel();
        FriendsPresenter presenter = new FriendsPresenter(viewModel);
        FriendsController controller = new FriendsController(new FriendsInteractor(username, dataAccess, presenter));
        SwingNode node = new SwingNode();
        StackPane viewport = new StackPane(node);
        viewport.setMinSize(0, 0);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(viewport.widthProperty());
        clip.heightProperty().bind(viewport.heightProperty());
        viewport.setClip(clip);
        SwingUtilities.invokeLater(() -> {
            JScrollPane scroll = new JScrollPane(new FriendsView(controller, viewModel, sessionActive));
            scroll.setBorder(BorderFactory.createEmptyBorder());
            scroll.setMinimumSize(new Dimension(0, 0));
            node.setContent(scroll);
        });
        register("Friends", FriendsViewModel.VIEW_NAME, viewport);
        return this;
    }

    public ContentBuilder addStudyHistoryView() {
        ViewStudyHistoryViewModel viewModel = new ViewStudyHistoryViewModel();
        ViewStudyHistoryOutputBoundary presenter = new ViewStudyHistoryPresenter(viewModel);
        ViewStudyHistoryInputBoundary interactor =
                new ViewStudyHistoryInteractor(studySessionDao, presenter);
        ViewStudyHistoryController controller = new ViewStudyHistoryController(interactor);

        StudyHistoryChart chart = new StudyHistoryChart();
        chart.setPrefHeight(260);
        SwingNode node = new SwingNode();

        SwingUtilities.invokeLater(() -> {
            historyView = new ViewStudyHistoryPanel(viewModel, controller, studySessionActive);
            historyView.setOnHistoryUpdated(entries ->
                    Platform.runLater(() -> {
                        if (studySessionActive.getAsBoolean()) {
                            chart.setEntries(entries);
                        }
                    }));
            node.setContent(historyView);
            historyView.refreshSavedStudy();
        });

        VBox historyPage = new VBox(8, chart, node);
        VBox.setVgrow(node, Priority.ALWAYS);
        register("Study History", ViewStudyHistoryViewModel.VIEW_NAME, historyPage);
        return this;
    }

    public ContentBuilder addFocusSessionView(PlaybackDataAccess playbackData) {

        FocusSessionViewModel viewModel =
                new FocusSessionViewModel();

        FocusSessionPresenter presenter =
                new FocusSessionPresenter(viewModel);

        Label saveStatus = new Label();
        saveStatus.setWrapText(true);
        saveStatus.managedProperty().bind(saveStatus.textProperty().isNotEmpty());
        Button retry = new Button("Retry save");
        focusSaves = new FocusSessionSaveQueue(studySessionDao, studySessionActive,
                () -> SwingUtilities.invokeLater(this::refreshSavedStudy), saveStatus, retry);
        FocusSessionInteractor interactor =
                new FocusSessionInteractor(presenter, (id, seconds) -> { }, focusSaves::enqueue,
                        Clock.systemDefaultZone());

        FocusSessionController controller =
                new FocusSessionController(interactor);

        FocusSessionView view = new FocusSessionView();

        view.getChildren().addAll(saveStatus, retry);
        view.setFocusSessionController(controller);
        view.setFocusSessionViewModel(viewModel);
        connectPlayback(view, playbackData);

        FocusWeatherView combined = new FocusWeatherView(view, buildWeatherView());

        register("Focus Session", "focus session", combined);

        return this;
    }

    private void connectPlayback(FocusSessionView view, PlaybackDataAccess data) {
        playbackWrites = Executors.newSingleThreadExecutor(command -> playbackWorker(command, "spotify-share"));
        playbackReads = Executors.newSingleThreadExecutor(command -> playbackWorker(command, "spotify-friends"));
        playbackSharing = new PlaybackSharing(data, UUID.randomUUID(), playbackWrites, playbackReads,
                Platform::runLater, studySessionActive,
                friends -> view.setFriendActivity(friends.stream()
                        .map(friend -> friend.getUsername() + " · " + friend.getTrack())
                        .collect(Collectors.toList())),
                view::showFriendPlaybackError, view::showSharingStatus);
        view.setSongSharingHandler(playbackSharing::update);
        friendPlaybackPoll = new Timeline(new KeyFrame(Duration.seconds(30),
                event -> playbackSharing.refreshFriends()));
        friendPlaybackPoll.setCycleCount(Timeline.INDEFINITE);
        view.sceneProperty().addListener((observable, previous, scene) -> {
            if (scene == null) {
                friendPlaybackPoll.stop();
                playbackSharing.show(false);
            }
            else {
                playbackSharing.show(true);
                friendPlaybackPoll.playFromStart();
            }
        });
    }

    private static Thread playbackWorker(Runnable command, String name) {
        Thread thread = new Thread(command, name);
        thread.setDaemon(true);
        return thread;
    }

    void closePlayback(Runnable afterClear) {
        friendPlaybackPoll.stop();
        playbackSharing.close(() -> {
            playbackWrites.shutdown();
            playbackReads.shutdown();
            afterClear.run();
        });
    }

    boolean hasPendingFocusSaves() {
        return focusSaves != null && focusSaves.hasPending();
    }

    private void refreshSavedStudy() {
        if (studySessionActive.getAsBoolean()) {
            if (historyView != null) {
                historyView.refreshSavedStudy();
            }
            if (studyGoalView != null) {
                studyGoalView.refreshSavedStudy();
            }
        }
    }

    public WeatherView buildWeatherView() {
        WeatherViewModel weatherViewModel = new WeatherViewModel();
        WeatherDataInterface weatherData = new WeatherData();

        WeatherOutputBoundary weatherPresenter = new WeatherPresenter(weatherViewModel);
        WeatherInputBoundary weatherInteractor = new WeatherInteractor(weatherData, weatherPresenter);
        WeatherController weatherController = new WeatherController(weatherInteractor);

        WeatherView weatherView = new WeatherView(weatherViewModel);
        weatherView.setWeatherController(weatherController);

        return weatherView;
    }
}
