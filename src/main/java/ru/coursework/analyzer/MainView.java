package ru.coursework.analyzer;

import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Пользовательский интерфейс анализа, построенный целиком на элементах JavaFX. */
public class MainView extends BorderPane {
    private static final Logger LOGGER = LogManager.getLogger(MainView.class);
    private final Stage owner;
    private final TextField pathField = new TextField();
    private final Button browseButton = FxControls.button("Открыть файл…", this::chooseFile);
    private final Button analyzeButton = FxControls.button("Анализировать", this::analyze);
    private final Button pdfButton = FxControls.button("Сохранить PDF", this::choosePdf);
    private final MenuButton examplesButton = new MenuButton("Примеры");
    private final Label resultLabel = FxControls.label("Ожидает документа", "result-title");
    private final Label fileLabel = FxControls.label("Выберите файл или откройте пример", "muted");
    private final Label wordsLabel = FxControls.label("—", "metric-number");
    private final Label matchesLabel = FxControls.label("—", "metric-number");
    private final Label statusLabel = FxControls.label("Готово к работе", "muted");
    private final Label rowsLabel = FxControls.label("", "muted");
    private final ComboBox<Object> topicFilter = new ComboBox<>();
    private final CheckBox foundOnly = new CheckBox("Только найденные");
    private final TableView<AnalysisResult.Entry> table = new TableView<>();
    private final TextArea documentText = new TextArea();
    private final TopicChart chart = new TopicChart();
    private final StackPane pages = new StackPane();
    private final StackPane overview = new StackPane();
    private final ToggleGroup navigation = new ToggleGroup();
    private final Map<String, Node> views = new LinkedHashMap<>();
    private Map<Topic, List<Keyword>> dictionaries = new EnumMap<>(Topic.class);
    private AnalysisResult result;
    private Path sourceFile;
    private DictionaryWindow dictionaryWindow;
    private boolean analyzing;
    private boolean saving;

    /** Создаёт главное окно и загружает справочные словари. */
    public MainView(Stage owner) {
        this.owner = owner;
        setPadding(new Insets(16, 20, 12, 20));
        setTop(new VBox(10, header(), documentBar(), summary()));
        BorderPane.setMargin(getTop(), new Insets(0, 0, 10, 0));
        setCenter(workspace());
        setBottom(statusLabel);
        BorderPane.setMargin(statusLabel, new Insets(10, 0, 0, 0));
        configureActions();
        loadDictionaries();
        updateButtons();
    }

    /** Создаёт шапку с названием, примерами и кнопкой словарей. */
    private HBox header() {
        Label icon = FxControls.label("▤", "app-icon");
        Label title = FxControls.label("Анализатор тематики текста", "app-title");
        configureExamples();
        HBox row = new HBox(12, icon, title, FxControls.spacer(), examplesButton,
                FxControls.button("Словари", this::openDictionaries));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** Создаёт строку выбора исходного документа. */
    private HBox documentBar() {
        pathField.setPromptText("Выберите документ TXT, DOC или DOCX");
        HBox.setHgrow(pathField, Priority.ALWAYS);
        analyzeButton.getStyleClass().add("primary");
        HBox row = new HBox(10, FxControls.label("Документ", "strong"), pathField, browseButton, analyzeButton);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10, 12, 10, 14));
        row.getStyleClass().add("card");
        return row;
    }

    /** Создаёт итоговую карточку с названием темы и двумя счётчиками. */
    private HBox summary() {
        VBox title = new VBox(4, resultLabel, fileLabel);
        title.setMinWidth(0);
        resultLabel.setWrapText(true);
        HBox.setHgrow(title, Priority.ALWAYS);
        HBox row = new HBox(24, title, new Separator(Orientation.VERTICAL),
                metric(wordsLabel, "Слов в тексте"), metric(matchesLabel, "Совпадений"));
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(12, 16, 12, 16));
        row.getStyleClass().add("card");
        return row;
    }

    /** Создаёт числовой показатель итоговой карточки. */
    private VBox metric(Label number, String title) {
        VBox block = new VBox(2, number, FxControls.label(title, "muted"));
        block.setMinWidth(110);
        return block;
    }

    /** Создаёт навигацию и независимые полноразмерные представления результата. */
    private BorderPane workspace() {
        overview.getChildren().add(FxControls.empty("Начните с документа", "Откройте TXT, DOC или DOCX либо выберите пример сверху"));
        documentText.setEditable(false);
        documentText.setWrapText(true);
        documentText.setPromptText("После анализа здесь появится текст документа");
        views.put("Обзор", overview);
        views.put("Совпадения", matchesView());
        views.put("Текст документа", documentText);
        HBox toolbar = toolbar();
        pages.getChildren().setAll(overview);
        BorderPane area = new BorderPane(pages, toolbar, null, null, null);
        area.getStyleClass().add("card");
        return area;
    }

    /** Создаёт кнопки представлений и единственную кнопку экспорта. */
    private HBox toolbar() {
        HBox toolbar = new HBox(7);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(8, 10, 8, 10));
        toolbar.getStyleClass().add("toolbar");
        views.forEach((title, view) -> {
            ToggleButton tab = new ToggleButton(title);
            tab.setToggleGroup(navigation);
            tab.setOnAction(event -> { tab.setSelected(true); pages.getChildren().setAll(view); });
            toolbar.getChildren().add(tab);
        });
        navigation.getToggles().get(0).setSelected(true);
        toolbar.getChildren().addAll(FxControls.spacer(), pdfButton);
        pdfButton.setTooltip(new Tooltip("Результат, диаграмма и статистика найденных слов в одном PDF"));
        return toolbar;
    }

    /** Создаёт таблицу со счётчиками, процентами и пользовательскими фильтрами. */
    private BorderPane matchesView() {
        configureColumns();
        topicFilter.getItems().add("Все тематики");
        topicFilter.getItems().addAll(Arrays.asList(Topic.values()));
        topicFilter.getSelectionModel().selectFirst();
        topicFilter.setPrefWidth(195);
        foundOnly.setSelected(true);
        HBox filters = new HBox(12, FxControls.label("Совпадения", "section-title"), rowsLabel,
                FxControls.spacer(), topicFilter, foundOnly);
        filters.setAlignment(Pos.CENTER_LEFT);
        BorderPane view = new BorderPane(table, filters, null, null, null);
        view.setPadding(new Insets(14, 18, 16, 18));
        BorderPane.setMargin(filters, new Insets(0, 0, 12, 0));
        return view;
    }

    /** Задаёт типы колонок, числовую сортировку и формат процентов. */
    private void configureColumns() {
        FxControls.table(table);
        var topic = FxControls.<AnalysisResult.Entry, String>column("Тематика", entry -> entry.getTopic().getTitle(), 190);
        var expression = FxControls.<AnalysisResult.Entry, String>column("Слово или выражение", AnalysisResult.Entry::getExpression, 460);
        var count = FxControls.<AnalysisResult.Entry, Integer>column("Вхождения", AnalysisResult.Entry::getCount, 125);
        var percent = FxControls.<AnalysisResult.Entry, Double>column("% от слов", entry -> result.getWordPercent(entry.getCount()), 125);
        percent.setCellFactory(column -> percentageCell());
        count.setStyle("-fx-alignment: CENTER-RIGHT;");
        table.getColumns().add(topic);
        table.getColumns().add(expression);
        table.getColumns().add(count);
        table.getColumns().add(percent);
        table.setPlaceholder(FxControls.empty("Совпадений нет", "Выберите документ или измените фильтр"));
    }

    /** Создаёт ячейку с двумя десятичными знаками и русским разделителем. */
    private TableCell<AnalysisResult.Entry, Double> percentageCell() {
        return new TableCell<>() {
            /** Обновляет отображаемое числовое значение при прокрутке таблицы. */
            @Override protected void updateItem(Double value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : String.format(Locale.forLanguageTag("ru"), "%.2f", value));
                setAlignment(Pos.CENTER_RIGHT);
            }
        };
    }

    /** Подключает действия ввода пути и фильтров таблицы. */
    private void configureActions() {
        pathField.setOnAction(event -> analyze());
        topicFilter.setOnAction(event -> refreshTable());
        foundOnly.setOnAction(event -> refreshTable());
    }

    /** Заполняет меню демонстрационными документами для всех шести тематик. */
    private void configureExamples() {
        Arrays.stream(Topic.values()).forEach(topic -> exampleItem(topic.getTitle(), topic.getFileName()));
        examplesButton.getItems().add(new SeparatorMenuItem());
        exampleItem("Смешанный текст", "mixed.txt");
        exampleItem("Нейтральный текст", "unknown.txt");
    }

    /** Добавляет пункт, который открывает пример и сразу выполняет анализ. */
    private void exampleItem(String title, String filename) {
        MenuItem item = new MenuItem(title);
        item.setOnAction(event -> { pathField.setText(AppPaths.examplesDirectory().resolve(filename).toString()); analyze(); });
        examplesButton.getItems().add(item);
    }

    /** Открывает стандартное окно выбора поддерживаемого документа. */
    private void chooseFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Выберите документ для анализа");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Документы TXT, DOC, DOCX", "*.txt", "*.doc", "*.docx", "*.TXT", "*.DOC", "*.DOCX"));
        if (Files.isDirectory(AppPaths.examplesDirectory())) chooser.setInitialDirectory(AppPaths.examplesDirectory().toFile());
        File file = chooser.showOpenDialog(owner);
        if (file != null) pathField.setText(file.getAbsolutePath());
    }

    /** Проверяет путь и запускает чтение и анализ в отдельном потоке. */
    private void analyze() {
        if (analyzing) return;
        try {
            String input = pathField.getText().trim();
            if (input.isEmpty()) throw new IllegalArgumentException("Укажите путь к документу.");
            if (input.startsWith("\"") && input.endsWith("\"")) input = input.substring(1, input.length() - 1);
            startAnalysis(Path.of(input).toAbsolutePath().normalize());
        } catch (RuntimeException e) { showError(e); }
    }

    /** Создаёт фоновую задачу и обработчики успешного и ошибочного результата. */
    private void startAnalysis(Path path) {
        analyzing = true;
        statusLabel.setText("Чтение и анализ документа…");
        updateButtons();
        Task<AnalysisResult> task = analysisTask(path);
        task.setOnSucceeded(event -> { showResult(path, task.getValue()); analyzing = false; updateButtons(); });
        task.setOnFailed(event -> { clearResult(); analyzing = false; updateButtons(); showError(task.getException()); });
        new Thread(task, "document-analysis").start();
    }

    /** Возвращает задачу, которая не обращается к элементам интерфейса из рабочего потока. */
    private Task<AnalysisResult> analysisTask(Path path) {
        return new Task<>() {
            private String text;
            private Map<Topic, List<Keyword>> loaded;
            /** Читает документ и вычисляет неизменяемый результат анализа. */
            @Override protected AnalysisResult call() throws Exception {
                text = new TextReader().read(path);
                loaded = new DictionaryLoader().load();
                return new TextAnalyzer().analyze(text, loaded);
            }
            /** Передаёт исходный текст и загруженные словари в поток JavaFX. */
            @Override protected void succeeded() {
                dictionaries = loaded;
                documentText.setText(text);
                documentText.positionCaret(0);
            }
        };
    }

    /** Отображает новый итог, диаграмму и статистику документа. */
    private void showResult(Path path, AnalysisResult analysis) {
        result = analysis;
        sourceFile = path;
        resultLabel.setText(analysis.getTopicName());
        resultLabel.setTooltip(new Tooltip(analysis.getTopicName()));
        fileLabel.setText(path.getFileName().toString());
        wordsLabel.setText(Integer.toString(analysis.getWordCount()));
        matchesLabel.setText(Integer.toString(analysis.getMatchCount()));
        chart.setResult(analysis);
        overview.getChildren().setAll(chart);
        refreshTable();
        navigation.getToggles().get(0).setSelected(true);
        pages.getChildren().setAll(overview);
        statusLabel.setText("Анализ завершён · " + path.getFileName());
    }

    /** Удаляет предыдущие результаты после ошибки чтения нового документа. */
    private void clearResult() {
        result = null;
        sourceFile = null;
        chart.setResult(null);
        table.getItems().clear();
        documentText.clear();
        resultLabel.setText("Не удалось выполнить анализ");
        fileLabel.setText("Проверьте файл и повторите попытку");
        wordsLabel.setText("—");
        matchesLabel.setText("—");
        rowsLabel.setText("");
        statusLabel.setText("Ошибка чтения или анализа");
        overview.getChildren().setAll(FxControls.empty("Проверьте документ", "Можно выбрать другой файл или открыть готовый пример"));
    }

    /** Применяет фильтры только к просмотру; полный PDF использует исходный результат. */
    private void refreshTable() {
        if (result == null) return;
        Object selected = topicFilter.getValue();
        List<AnalysisResult.Entry> rows = result.getEntries().stream()
                .filter(entry -> !foundOnly.isSelected() || entry.getCount() > 0)
                .filter(entry -> !(selected instanceof Topic) || entry.getTopic() == selected)
                .sorted(Comparator.comparingInt(AnalysisResult.Entry::getCount).reversed()).toList();
        table.setItems(FXCollections.observableArrayList(rows));
        table.sort();
        rowsLabel.setText("Записей: " + rows.size());
    }

    /** Загружает словари при старте, сохраняя возможность исправить их и повторить анализ. */
    private void loadDictionaries() {
        try { dictionaries = new DictionaryLoader().load(); }
        catch (Exception e) { LOGGER.error("Не удалось загрузить словари", e); statusLabel.setText("Проверьте файлы в папке dictionaries"); }
    }

    /** Открывает справочник в отдельном окне с собственным поиском и страницами. */
    private void openDictionaries() {
        if (dictionaryWindow == null) dictionaryWindow = new DictionaryWindow(owner);
        dictionaryWindow.setDictionaries(dictionaries);
        dictionaryWindow.show();
        dictionaryWindow.toFront();
    }

    /** Запрашивает имя PDF и подтверждение замены существующего отчёта. */
    private void choosePdf() {
        if (result == null || saving) return;
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Сохранить отчёт PDF");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Отчёт PDF", "*.pdf"));
        chooser.setInitialFileName("Отчёт_" + sourceFile.getFileName().toString().replaceFirst("\\.[^.]+$", "") + ".pdf");
        if (Files.isDirectory(sourceFile.getParent())) chooser.setInitialDirectory(sourceFile.getParent().toFile());
        File file = chooser.showSaveDialog(owner);
        if (file == null) return;
        Path output = file.toPath();
        if (!output.toString().toLowerCase(Locale.ROOT).endsWith(".pdf")) output = Path.of(output + ".pdf");
        savePdf(output);
    }

    /** Сохраняет снимок текущего результата в фоне, не блокируя окно. */
    private void savePdf(Path output) {
        saving = true;
        updateButtons();
        statusLabel.setText("Создание отчёта PDF…");
        AnalysisResult snapshot = result;
        Path source = sourceFile;
        Task<Void> task = new Task<>() {
            /** Создаёт единый PDF из результата, захваченного при нажатии кнопки. */
            @Override protected Void call() throws Exception { new ReportWriter().write(output, source, snapshot); return null; }
        };
        task.setOnSucceeded(event -> { saving = false; updateButtons(); statusLabel.setText("PDF сохранён: " + output.getFileName()); });
        task.setOnFailed(event -> { saving = false; updateButtons(); statusLabel.setText("Не удалось сохранить PDF"); showError(task.getException()); });
        new Thread(task, "pdf-export").start();
    }

    /** Обновляет доступность действий с учётом фоновых задач. */
    private void updateButtons() {
        browseButton.setDisable(analyzing);
        analyzeButton.setDisable(analyzing);
        examplesButton.setDisable(analyzing);
        pdfButton.setDisable(analyzing || saving || result == null);
        analyzeButton.setText(analyzing ? "Анализ…" : "Анализировать");
        pdfButton.setText(saving ? "Сохранение…" : "Сохранить PDF");
    }

    /** Записывает ошибку в журнал и показывает понятное сообщение пользователю. */
    void showError(Throwable error) {
        LOGGER.error("Ошибка действия: {}", error.getMessage(), error);
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(owner);
        alert.setTitle("Ошибка");
        alert.setHeaderText("Не удалось выполнить действие");
        alert.setContentText(error.getMessage() == null ? "Проверьте файл и повторите попытку." : error.getMessage());
        alert.show();
    }
}
