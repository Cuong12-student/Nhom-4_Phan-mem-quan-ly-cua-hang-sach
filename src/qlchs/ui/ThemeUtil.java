package qlchs.ui;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.util.Duration;

public class ThemeUtil {

    public static final String BG = "#F5F7FB";
    public static final String SURFACE = "#FFFFFF";
    public static final String DARK = "#101828";
    public static final String TEXT = "#182033";
    public static final String MUTED = "#7D869E";
    public static final String PRIMARY = "#5B5CF0";
    public static final String PRIMARY_2 = "#7C3AED";
    public static final String SUCCESS = "#16A34A";
    public static final String DANGER = "#EF4444";
    public static final String WARNING = "#F59E0B";

    private ThemeUtil() {
    }

    public static String appBackground() {
        return "-fx-background-color: " + BG + ";";
    }

    public static String card() {
        return "-fx-background-color: white;"
                + "-fx-background-radius: 24;"
                + "-fx-border-color: rgba(16,24,40,0.04);"
                + "-fx-border-radius: 24;"
                + "-fx-effect: dropshadow(three-pass-box, rgba(16,24,40,0.08), 18, 0, 0, 6);";
    }

    public static String elevatedCard() {
        return "-fx-background-color: linear-gradient(to bottom right, #ffffff, #f8f9ff);"
                + "-fx-background-radius: 28;"
                + "-fx-border-color: rgba(91,92,240,0.10);"
                + "-fx-border-radius: 28;"
                + "-fx-effect: dropshadow(three-pass-box, rgba(16,24,40,0.11), 24, 0, 0, 8);";
    }

    public static String glassCard() {
        return "-fx-background-color: rgba(255,255,255,0.18);"
                + "-fx-background-radius: 26;"
                + "-fx-border-color: rgba(255,255,255,0.24);"
                + "-fx-border-radius: 26;"
                + "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.14), 20, 0, 0, 6);";
    }

    public static String input() {
        return "-fx-background-color: white;"
                + "-fx-background-radius: 24;"
                + "-fx-border-color: transparent;"
                + "-fx-padding: 11 16;"
                + "-fx-font-size: 14px;";
    }

    public static String button(String bg, String fg) {
        return "-fx-background-color: " + bg + ";"
                + "-fx-text-fill: " + fg + ";"
                + "-fx-font-weight: bold;"
                + "-fx-background-radius: 18;"
                + "-fx-padding: 12 18;"
                + "-fx-cursor: hand;";
    }

    public static String primaryButton() {
        return button(PRIMARY, "white");
    }

    public static String darkButton() {
        return button(DARK, "white");
    }

    public static String ghostButton() {
        return "-fx-background-color: #EEF1F6;"
                + "-fx-text-fill: #333B55;"
                + "-fx-font-weight: bold;"
                + "-fx-background-radius: 18;"
                + "-fx-padding: 10 16;"
                + "-fx-cursor: hand;";
    }

    public static String chip(boolean active) {
        if (active) {
            return "-fx-background-color: " + PRIMARY + ";"
                    + "-fx-text-fill: white;"
                    + "-fx-font-weight: bold;"
                    + "-fx-background-radius: 18;"
                    + "-fx-padding: 10 18;"
                    + "-fx-cursor: hand;";
        }
        return "-fx-background-color: #EEF1F6;"
                + "-fx-text-fill: #5D6685;"
                + "-fx-font-weight: bold;"
                + "-fx-background-radius: 18;"
                + "-fx-padding: 10 18;"
                + "-fx-cursor: hand;";
    }

    public static String titleText(int size) {
        return "-fx-font-size: " + size + "px;"
                + "-fx-font-weight: 900;"
                + "-fx-text-fill: " + TEXT + ";";
    }

    public static String mutedText(int size) {
        return "-fx-font-size: " + size + "px;"
                + "-fx-text-fill: " + MUTED + ";";
    }

    public static DropShadow softShadow() {
        return new DropShadow(18, Color.color(0, 0, 0, 0.12));
    }

    public static DropShadow deepShadow() {
        return new DropShadow(28, Color.color(0, 0, 0, 0.18));
    }

    public static Button primaryBtn(String text) {
        Button btn = new Button(text);
        btn.setStyle(primaryButton());
        return btn;
    }

    public static Button darkBtn(String text) {
        Button btn = new Button(text);
        btn.setStyle(darkButton());
        return btn;
    }

    public static Button ghostBtn(String text) {
        Button btn = new Button(text);
        btn.setStyle(ghostButton());
        return btn;
    }

    public static void hoverLift(Node node) {
        node.setOnMouseEntered(e -> {
            ScaleTransition scale = new ScaleTransition(Duration.millis(170), node);
            scale.setToX(1.035);
            scale.setToY(1.035);

            TranslateTransition move = new TranslateTransition(Duration.millis(170), node);
            move.setToY(-6);

            new ParallelTransition(scale, move).play();
        });

        node.setOnMouseExited(e -> {
            ScaleTransition scale = new ScaleTransition(Duration.millis(170), node);
            scale.setToX(1.0);
            scale.setToY(1.0);

            TranslateTransition move = new TranslateTransition(Duration.millis(170), node);
            move.setToY(0);

            new ParallelTransition(scale, move).play();
        });
    }

    public static void fadeIn(Node node) {
        FadeTransition fade = new FadeTransition(Duration.millis(260), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    public static void popIn(Node node) {
        node.setOpacity(0);
        node.setScaleX(0.96);
        node.setScaleY(0.96);

        FadeTransition fade = new FadeTransition(Duration.millis(240), node);
        fade.setFromValue(0);
        fade.setToValue(1);

        ScaleTransition scale = new ScaleTransition(Duration.millis(240), node);
        scale.setToX(1.0);
        scale.setToY(1.0);

        new ParallelTransition(fade, scale).play();
    }
}
