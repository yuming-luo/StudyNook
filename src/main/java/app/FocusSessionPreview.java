
package app;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import view.StudyNookView;

public class FocusSessionPreview extends Application {

    @Override
    public void start(Stage primaryStage) {

        // Create your main study screen
        StudyNookView studyNookView = new StudyNookView();

        // Create the window content
        Scene scene = new Scene(studyNookView, 1000, 650);

        // Set up the window
        primaryStage.setTitle("Study Nook");
        primaryStage.setScene(scene);

        // Display the window
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

