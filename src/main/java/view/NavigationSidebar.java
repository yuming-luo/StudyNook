
package view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;

public class NavigationSidebar extends VBox {

    private boolean expanded = false;

    private final Button menuButton = new Button("☰");
    private final VBox navigationButtons = new VBox(10);

    public NavigationSidebar() {
        setSpacing(10);
        setPadding(new Insets(10));
        setAlignment(Pos.TOP_LEFT);

        setStyle("-fx-background-color: #899B77;");

        Button focusButton = new Button("Focus Session");
        Button goalButton = new Button("Study Goal");
        Button historyButton = new Button("Study History");
        Button logoutButton = new Button("Log Out");

        navigationButtons.getChildren().addAll(
                focusButton,
                goalButton,
                historyButton,
                logoutButton
        );

        getChildren().addAll(menuButton, navigationButtons);

        menuButton.setOnAction(event -> toggleSidebar());

        updateSidebar();
    }

    private void toggleSidebar() {
        expanded = !expanded;
        updateSidebar();
    }

    private void updateSidebar() {
        navigationButtons.setVisible(expanded);
        navigationButtons.setManaged(expanded);

        double width = expanded ? 170 : 60;

        setPrefWidth(width);
        setMinWidth(width);
        setMaxWidth(width);
    }

}
