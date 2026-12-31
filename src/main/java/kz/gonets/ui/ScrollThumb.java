package kz.gonets.ui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.ScrollBar;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.util.function.Consumer;

/**
 * Мелочи полос прокрутки.
 * <ul>
 *   <li>{@link #install}: минимальная длина ползунка, вертикального и горизонтального. Когда текста очень много, ползунок JavaFX сжимается до пары пикселей;
 *       поверх него рисуется «таблетка» нужной длины (обычная раскладка не меняется, скругления не искажаются).</li>
 *   <li>{@link #gap}: пока полосы нет, справа остаётся пустое место её ширины, поэтому содержимое не прыгает по ширине,
 *       когда полоса появляется или исчезает.</li>
 * </ul>
 */
public final class ScrollThumb {
    private ScrollThumb() {}

    /** Вызывает action для каждой полосы нужного направления внутри node: полосы создаются скином уже после показа. */
    private static void forEachBar(Node node, Orientation dir, Consumer<ScrollBar> action) {
        Runnable go = () -> {
            for (Node n : node.lookupAll(".scroll-bar")) {
                if (n instanceof ScrollBar sb && sb.getOrientation() == dir && sb.getProperties().putIfAbsent("gn-seen-" + action.hashCode(), true) == null) action.accept(sb);
            }
        };
        node.sceneProperty().addListener((o, a, b) -> { if (b != null) Platform.runLater(go); });
        if (node.getScene() != null) Platform.runLater(go);
        Platform.runLater(() -> Platform.runLater(go));
    }

    /** Ползунок не короче min пикселей. */
    public static void install(Node node, double min) {
        forEachBar(node, Orientation.VERTICAL, sb -> attach(sb, min));
        forEachBar(node, Orientation.HORIZONTAL, sb -> attach(sb, min));
    }

    /** Добавляет node класс no-vbar, пока вертикальной полосы нет (в CSS на этот класс задан отступ справа). */
    public static void gap(Node node) {
        forEachBar(node, Orientation.VERTICAL, sb -> {
            Runnable upd = () -> {
                node.getStyleClass().remove("no-vbar");
                if (!sb.isVisible()) node.getStyleClass().add("no-vbar");
            };
            sb.visibleProperty().addListener((o, a, b) -> upd.run());
            upd.run();
        });
    }

    private static void attach(ScrollBar sb, double min) {
        attach(sb, min, 0);
    }

    /** Ползунок появляется вместе со скином полосы, а скин создаётся позже показа: пока его нет, пробуем снова. */
    private static void attach(ScrollBar sb, double min, int attempt) {
        Platform.runLater(() -> {
            Node thumb = sb.lookup(".thumb");
            if (!(thumb instanceof StackPane pane)) {
                if (attempt < 40) {
                    if (attempt == 0) sb.skinProperty().addListener((o, a, b) -> { if (b != null) attach(sb, min, 1); });
                    attach(sb, min, attempt + 1);
                }
                return;
            }
            if (pane.getProperties().putIfAbsent("gn-pill", true) != null) return;
            Region pill = new Region();
            pill.getStyleClass().add("thumb-pill");
            pill.setManaged(false);
            pill.setVisible(false);
            pane.getChildren().add(pill);
            boolean hor = sb.getOrientation() == Orientation.HORIZONTAL;
            Runnable fix = () -> {
                Insets in = sb.getInsets();
                double len = hor ? pane.getWidth() : pane.getHeight();
                double start = hor ? in.getLeft() : in.getTop();
                double range = hor ? sb.getWidth() - in.getRight() - start : sb.getHeight() - in.getBottom() - start;
                if (len <= 0 || len >= min || range <= min) {
                    pill.setVisible(false);
                    pane.getStyleClass().remove("fat");
                    return;
                }
                // доля прокрутки берётся из значения полосы: ползунок двигается через translateX/translateY, и по нему считать нельзя
                double span = sb.getMax() - sb.getMin();
                double frac = span <= 0 ? 0 : Math.max(0, Math.min(1, (sb.getValue() - sb.getMin()) / span));
                double pos = start + frac * (range - min);
                if (hor) pill.resizeRelocate(pos - pane.getLayoutX() - pane.getTranslateX(), 0, min, pane.getHeight());
                else pill.resizeRelocate(0, pos - pane.getLayoutY() - pane.getTranslateY(), pane.getWidth(), min);
                pill.setVisible(true);
                if (!pane.getStyleClass().contains("fat")) pane.getStyleClass().add("fat");
            };
            pane.layoutXProperty().addListener((o, a, b) -> fix.run());
            pane.translateXProperty().addListener((o, a, b) -> fix.run());
            pane.layoutYProperty().addListener((o, a, b) -> fix.run());
            pane.translateYProperty().addListener((o, a, b) -> fix.run());
            sb.valueProperty().addListener((o, a, b) -> fix.run());
            sb.maxProperty().addListener((o, a, b) -> fix.run());
            sb.minProperty().addListener((o, a, b) -> fix.run());
            pane.heightProperty().addListener((o, a, b) -> fix.run());
            pane.widthProperty().addListener((o, a, b) -> fix.run());
            sb.widthProperty().addListener((o, a, b) -> fix.run());
            sb.heightProperty().addListener((o, a, b) -> fix.run());
            fix.run();
        });
    }
}
