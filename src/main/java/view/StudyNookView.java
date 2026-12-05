package view;

import javafx.scene.layout.BorderPane;

public class StudyNookView extends BorderPane {

    public StudyNookView() {

        // Create the sidebar
        NavigationSidebar sidebar = new NavigationSidebar();

        // Create the focus session interface
        FocusSessionView focusSessionView = new FocusSessionView();

        // Place components in the layout
        this.setLeft(sidebar);
        this.setCenter(focusSessionView);
    }
}