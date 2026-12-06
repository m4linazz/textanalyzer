package ru.coursework.analyzer;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.stage.Screen;
import javafx.stage.Stage;
import java.util.*;

/** Отдельное окно JavaFX со словарями, поиском и постраничным просмотром. */
public class DictionaryWindow extends Stage {
    private final TextField searchField = new TextField();
    private final TableView<Keyword> table = new TableView<>();
    private final Label totalLabel = FxControls.label("", "muted");
    private final Label titleLabel = FxControls.label("", "result-title");
    private final Label countLabel = FxControls.label("", "muted");
    private final Label pageLabel = new Label();
    private final Button previous = FxControls.button("← Назад", () -> changePage(-1));
    private final Button next = FxControls.button("Далее →", () -> changePage(1));
    private final Map<Topic, ToggleButton> buttons = new EnumMap<>(Topic.class);
    private Map<Topic, List<Keyword>> dictionaries = new EnumMap<>(Topic.class);
    private List<Keyword> filtered = List.of();
    private Topic selected = Topic.MEDICINE;
    private int pageIndex;
    private int pageSize = 12;

    /** Создаёт справочник, связанный с главным окном приложения. */
    public DictionaryWindow(Stage owner) {
        initOwner(owner);
        setTitle("Словари тематик");
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(20, 22, 18, 22));
        root.setTop(new VBox(6, FxControls.label("Словари тематик", "app-title"), totalLabel));
        root.setLeft(topics());
        root.setCenter(content());
        BorderPane.setMargin(root.getLeft(), new Insets(18, 18, 0, 0));
        BorderPane.setMargin(root.getCenter(), new Insets(18, 0, 0, 0));
        var screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, Math.min(1120, screen.getWidth() - 40), Math.min(760, screen.getHeight() - 50));
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        scene.setOnKeyPressed(event -> { if (event.getCode() == KeyCode.ESCAPE) close(); });
        setScene(scene);
        setMinWidth(920);
        setMinHeight(610);
        select(Topic.MEDICINE);
    }

    /** Обновляет данные после перезагрузки внешних словарей главным окном. */
    public void setDictionaries(Map<Topic, List<Keyword>> dictionaries) {
        this.dictionaries = dictionaries;
        int total = dictionaries.values().stream().mapToInt(List::size).sum();
        totalLabel.setText(total + " записей в шести словарях · выберите тематику слева");
        buttons.forEach((topic, button) -> button.setText(topic.getTitle() + "\n" + dictionaries.getOrDefault(topic, List.of()).size() + " записей"));
        filter();
    }

    /** Создаёт переключатели тематик с одинаковой шириной и высотой. */
    private VBox topics() {
        VBox column = new VBox(8, FxControls.label("ВЫБЕРИТЕ ТЕМАТИКУ", "muted"));
        column.setPrefWidth(225);
        Arrays.stream(Topic.values()).forEach(topic -> {
            ToggleButton button = new ToggleButton(topic.getTitle());
            button.setMaxWidth(Double.MAX_VALUE);
            button.setMinHeight(66);
            button.setPrefHeight(66);
            button.setAlignment(Pos.CENTER_LEFT);
            button.setOnAction(event -> select(topic));
            buttons.put(topic, button);
            column.getChildren().add(button);
        });
        return column;
    }

    /** Создаёт область поиска, таблицу без длинной прокрутки и навигацию страниц. */
    private BorderPane content() {
        searchField.setPromptText("Найти слово или выражение в этой тематике");
        searchField.textProperty().addListener((property, old, value) -> filter());
        HBox.setHgrow(searchField, Priority.ALWAYS);
        HBox caption = new HBox(titleLabel, FxControls.spacer(), countLabel);
        caption.setAlignment(Pos.CENTER_LEFT);
        HBox search = new HBox(10, searchField, FxControls.button("Сбросить", () -> searchField.clear()));
        configureTable();
        BorderPane panel = new BorderPane(table, new VBox(12, caption, search), null, pager(), null);
        panel.setPadding(new Insets(16, 18, 14, 18));
        panel.getStyleClass().add("card");
        BorderPane.setMargin(table, new Insets(12, 0, 12, 0));
        return panel;
    }

    /** Настраивает две колонки и число строк, помещающихся в окне. */
    private void configureTable() {
        FxControls.table(table);
        table.setFixedCellSize(38);
        table.getStyleClass().add("dictionary-table");
        table.getColumns().add(FxControls.column("Слово или выражение", word -> word.getExpression().replace("*", "…"), 500));
        table.getColumns().add(FxControls.column("Как ищется", this::searchMode, 190));
        table.setPlaceholder(new Label("Ничего не найдено"));
        table.heightProperty().addListener((property, old, height) -> {
            int capacity = Math.max(1, (int) ((height.doubleValue() - 38) / 38));
            if (capacity != pageSize) { pageIndex = pageIndex * pageSize / capacity; pageSize = capacity; showPage(); }
        });
    }

    /** Возвращает понятное название способа сопоставления словарной записи. */
    private String searchMode(Keyword word) {
        String expression = word.getExpression();
        return expression.contains(" ") ? "Фраза" : expression.endsWith("*") ? "Начало слова" : "Точное слово";
    }

    /** Создаёт кнопки страниц и пояснение многоточия. */
    private VBox pager() {
        HBox controls = new HBox(previous, FxControls.spacer(), pageLabel, FxControls.spacer(), next);
        controls.setAlignment(Pos.CENTER_LEFT);
        Label help = FxControls.label("Многоточие — начало слова: пациент… → пациента, пациентами.", "muted");
        return new VBox(12, controls, help);
    }

    /** Переключает тематику и сбрасывает поисковую строку. */
    private void select(Topic topic) {
        selected = topic;
        buttons.forEach((value, button) -> button.setSelected(value == topic));
        titleLabel.setText(topic.getTitle());
        searchField.clear();
        filter();
    }

    /** Ищет в выбранном словаре без учёта регистра и показывает первую страницу. */
    private void filter() {
        String query = TextAnalyzer.normalize(searchField.getText()).replace("*", "").replace("…", "");
        List<Keyword> entries = dictionaries.getOrDefault(selected, List.of());
        filtered = entries.stream().filter(word -> matches(word, query)).toList();
        pageIndex = 0;
        countLabel.setText(query.isEmpty() ? entries.size() + " записей" : "Найдено: " + filtered.size() + " из " + entries.size());
        showPage();
    }

    /** Сопоставляет запрос с записью, учитывая окончание склонённого слова. */
    private boolean matches(Keyword word, String query) {
        String expression = word.getExpression();
        String basis = expression.replace("*", "");
        return basis.contains(query) || (!basis.contains(" ") && expression.endsWith("*") && query.startsWith(basis));
    }

    /** Переключает текущую страницу на заданное смещение. */
    private void changePage(int offset) { pageIndex += offset; showPage(); }

    /** Показывает срез словаря и обновляет доступность кнопок страниц. */
    private void showPage() {
        int pages = Math.max(1, (filtered.size() + pageSize - 1) / pageSize);
        pageIndex = Math.max(0, Math.min(pageIndex, pages - 1));
        int first = pageIndex * pageSize;
        table.setItems(FXCollections.observableArrayList(filtered.subList(first, Math.min(first + pageSize, filtered.size()))));
        pageLabel.setText(filtered.isEmpty() ? "Ничего не найдено" : "Страница " + (pageIndex + 1) + " из " + pages);
        previous.setDisable(pageIndex == 0);
        next.setDisable(pageIndex == pages - 1);
    }
}
