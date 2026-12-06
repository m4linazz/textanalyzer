package ru.coursework.analyzer;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import java.util.Arrays;
import java.util.Locale;

/** Рисует крупную диаграмму JavaFX Canvas с общей шкалой процентов. */
public class TopicChart extends Region {
    private final Canvas canvas = new Canvas();
    private AnalysisResult result;
    private static final Color BLUE = Color.web("#3d64b1");
    private static final Color MUTED = Color.web("#707c8e");

    /** Создаёт холст, который подстраивается под размер рабочей области. */
    public TopicChart() {
        getChildren().add(canvas);
        setMinSize(0, 0);
        Tooltip.install(this, new Tooltip("Доля словарных совпадений не является вероятностью правильного ответа."));
    }

    /** Устанавливает результат для перерисовки диаграммы. */
    public void setResult(AnalysisResult result) { this.result = result; requestLayout(); }

    /** Обновляет размер холста и перерисовывает диаграмму при изменении окна. */
    @Override protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        GraphicsContext graphics = canvas.getGraphicsContext2D();
        graphics.setFill(Color.WHITE);
        graphics.fillRect(0, 0, getWidth(), getHeight());
        if (result == null) return;
        heading(graphics);
        grid(graphics);
        Arrays.stream(Topic.values()).forEach(topic -> bar(graphics, topic));
    }

    /** Рисует название и пояснение процентной шкалы. */
    private void heading(GraphicsContext graphics) {
        graphics.setTextAlign(TextAlignment.LEFT);
        graphics.setFont(Font.font("System", FontWeight.BOLD, 17));
        graphics.setFill(Color.web("#232f41"));
        graphics.fillText("Распределение тематик", 20, 27);
        graphics.setTextAlign(TextAlignment.RIGHT);
        graphics.setFont(Font.font(12));
        graphics.setFill(MUTED);
        graphics.fillText("Доля от всех словарных совпадений", getWidth() - 24, 27);
    }

    /** Рисует горизонтальную сетку и подписи от 0 до 100 процентов. */
    private void grid(GraphicsContext graphics) {
        graphics.setFont(Font.font(12));
        graphics.setTextAlign(TextAlignment.RIGHT);
        for (int percent = 0; percent <= 100; percent += 25) {
            double y = bottom() - plotHeight() * percent / 100;
            graphics.setStroke(Color.web("#e7ecf4"));
            graphics.strokeLine(62, y, getWidth() - 24, y);
            graphics.setFill(MUTED);
            graphics.fillText(percent + "%", 52, y + 4);
        }
    }

    /** Рисует один столбец с процентом, названием тематики и числом совпадений. */
    private void bar(GraphicsContext graphics, Topic topic) {
        double step = (getWidth() - 86) / Topic.values().length;
        double center = 62 + step * (topic.ordinal() + 0.5);
        double width = Math.min(112, step * 0.58);
        double height = result.getShare(topic) == 0 ? 0 : Math.max(3, plotHeight() * result.getShare(topic) / 100);
        int maximum = Arrays.stream(Topic.values()).mapToInt(result::getTotal).max().orElse(0);
        boolean leader = result.getTotal(topic) > 0 && result.getTotal(topic) == maximum;
        graphics.setFill(Color.web("#f6f8fc"));
        graphics.fillRoundRect(center - width / 2, 48, width, plotHeight(), 9, 9);
        graphics.setFill(leader ? BLUE : Color.web("#8fa8d3"));
        if (height > 0) graphics.fillRoundRect(center - width / 2, bottom() - height, width, height, 8, 8);
        barLabels(graphics, topic, center, height, leader, step);
    }

    /** Подписывает процент над столбцом и количество под названием тематики. */
    private void barLabels(GraphicsContext graphics, Topic topic, double center, double height, boolean leader, double step) {
        graphics.setTextAlign(TextAlignment.CENTER);
        graphics.setFill(leader ? BLUE : MUTED);
        graphics.setFont(Font.font("System", leader ? FontWeight.BOLD : FontWeight.NORMAL, 16));
        graphics.fillText(String.format(Locale.forLanguageTag("ru"), "%.1f %%", result.getShare(topic)), center, bottom() - height - 8);
        graphics.setFont(Font.font("System", leader ? FontWeight.BOLD : FontWeight.NORMAL, step < 150 ? 12 : 14));
        graphics.setFill(leader ? BLUE : Color.web("#232f41"));
        graphics.fillText(topic.getTitle(), center, bottom() + 21);
        graphics.setFill(MUTED);
        graphics.setFont(Font.font(12));
        graphics.fillText("Совпадений: " + result.getTotal(topic), center, bottom() + 39);
    }

    /** Возвращает координату основания столбцов. */
    private double bottom() { return Math.max(100, getHeight() - 48); }

    /** Возвращает доступную высоту процентной шкалы. */
    private double plotHeight() { return Math.max(40, bottom() - 48); }
}
