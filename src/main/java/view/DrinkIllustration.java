package view;

import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeType;

class DrinkIllustration extends Pane {
    private static final double CUP_HEIGHT = 50;
    private static final double CUP_BOTTOM = 82;
    private final Rectangle liquid = new Rectangle(150, CUP_BOTTOM - CUP_HEIGHT, 40, CUP_HEIGHT);

    DrinkIllustration() {
        setMinSize(208, 100);
        setPrefSize(208, 100);
        setMaxSize(208, 100);
        setMouseTransparent(true);

        Rectangle screen = rounded(23, 9, 103, 66, 12, "#516047");
        Rectangle display = rounded(28, 14, 93, 55, 8, "#F8E0E2");
        Rectangle keyboard = rounded(12, 72, 125, 12, 7, "#8B9F75");
        Circle camera = new Circle(75, 12, 1, Color.WHITE);

        Rectangle glass = rounded(150, CUP_BOTTOM - CUP_HEIGHT, 40, CUP_HEIGHT, 12, "#F8F2DF");
        Rectangle outline = rounded(150, CUP_BOTTOM - CUP_HEIGHT, 40, CUP_HEIGHT, 12, "transparent");
        outline.setStroke(Color.web("#516047"));
        outline.setStrokeType(StrokeType.INSIDE);
        outline.setStrokeWidth(2);

        liquid.setClip(rounded(150, CUP_BOTTOM - CUP_HEIGHT, 40, CUP_HEIGHT, 12, "white"));

        Rectangle straw = rounded(178, 18, 4, 34, 3, "#BD747B");
        straw.setRotate(13);

        getChildren().addAll(screen, display, camera, keyboard, glass, liquid, outline, straw);
        update("Matcha", 1);
    }

    void update(String drink, double fill) {
        String color;
        switch (drink) {
            case "Coffee":
                color = "#956751";
                break;
            case "Tea":
                color = "#CCA464";
                break;
            case "Water":
                color = "#91BCCE";
                break;
            default:
                color = "#88A757";
        }

        liquid.setFill(Color.web(color));
        double height = CUP_HEIGHT * Math.max(0, Math.min(1, fill));
        liquid.setHeight(height);
        liquid.setY(CUP_BOTTOM - height);
    }

    private static Rectangle rounded(double x, double y, double width, double height,
                                     double radius, String fill) {
        Rectangle rectangle = new Rectangle(x, y, width, height);
        rectangle.setArcWidth(radius);
        rectangle.setArcHeight(radius);
        rectangle.setFill(Color.web(fill));
        return rectangle;
    }
}