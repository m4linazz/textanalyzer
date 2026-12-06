package ru.coursework.analyzer;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.function.Function;

/** Общие элементы JavaFX, используемые главным окном и словарями. */
public final class FxControls {
    /** Запрещает создание экземпляров служебного класса. */
    private FxControls() { }

    /** Создаёт кнопку с единым оформлением и назначенным действием. */
    public static Button button(String title, Runnable action) {
        Button button = new Button(title);
        button.setOnAction(event -> action.run());
        return button;
    }

    /** Создаёт подпись с указанным классом CSS. */
    public static Label label(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        return label;
    }

    /** Возвращает растягивающийся промежуток для горизонтального контейнера. */
    public static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    /** Создаёт колонку с типизированным значением для корректной сортировки. */
    public static <T, R> TableColumn<T, R> column(String title, Function<T, R> value, double width) {
        TableColumn<T, R> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    /** Создаёт центральную заглушку для пустого документа или результата. */
    public static Node empty(String title, String description) {
        VBox lines = new VBox(10, label(title, "empty-title"), label(description, "muted"));
        lines.setAlignment(Pos.CENTER);
        StackPane container = new StackPane(lines);
        container.getStyleClass().add("surface");
        return container;
    }

    /** Задаёт одинаковую высоту строк и растягивание колонок таблицы. */
    public static <T> void table(TableView<T> table) {
        table.setFixedCellSize(36);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setEditable(false);
    }
}
