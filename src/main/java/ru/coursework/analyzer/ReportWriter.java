package ru.coursework.analyzer;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Один PDF: итог анализа, диаграмма и статистика только найденных записей. */
public class ReportWriter {
    private static final Logger LOGGER = LogManager.getLogger(ReportWriter.class);
    private static final float MARGIN = 36;
    private static final float WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;
    private static final float BOTTOM = PDRectangle.A4.getHeight() - 62;
    private static final Color TEXT = new Color(35, 47, 65);
    private static final Color MUTED = new Color(112, 124, 142);
    private static final Color BLUE = new Color(61, 100, 177);
    private static final Color PALE = new Color(239, 244, 253);
    private static final Color LINE = new Color(225, 230, 238);
    private static final Locale RUSSIAN = Locale.forLanguageTag("ru");

    /** Создаёт обработчик единого PDF-отчёта. */
    public ReportWriter() { }

    /** Создаёт PDF и заменяет выбранный файл только после успешного формирования. */
    public void write(Path output, Path source, AnalysisResult result) throws IOException {
        Path destination = output.toAbsolutePath().normalize();
        validateDestination(destination, source);
        LOGGER.info("Создание PDF: {}", destination);
        try (PDDocument document = new PDDocument()) {
            fillDocument(document, source, result);
            saveAtomic(document, destination);
        }
        LOGGER.info("PDF сохранён: {}", destination);
    }

    /** Запрещает сохранять отчёт поверх исходного документа. */
    private void validateDestination(Path destination, Path source) throws IOException {
        Path original = source.toAbsolutePath().normalize();
        if (destination.equals(original) || (Files.exists(destination) && Files.exists(original)
                && Files.isSameFile(destination, original))) {
            throw new IOException("Отчёт не должен заменять исходный документ.");
        }
    }

    /** Добавляет итог, диаграмму, ненулевые строки и номера страниц. */
    private void fillDocument(PDDocument document, Path source, AnalysisResult result) throws IOException {
        List<AnalysisResult.Entry> found = result.getEntries().stream().filter(entry -> entry.getCount() > 0)
                .sorted(Comparator.comparingInt(AnalysisResult.Entry::getCount).reversed()
                        .thenComparing(entry -> entry.getTopic().ordinal()).thenComparing(AnalysisResult.Entry::getExpression)).toList();
        PDType0Font regular = loadFont(document, "DejaVuSans.ttf");
        PDType0Font bold = loadFont(document, "DejaVuSans-Bold.ttf");
        document.getDocumentInformation().setTitle("Результаты анализа текста");
        document.getDocumentInformation().setCreator("TextTopicAnalyzer");
        try (Layout layout = new Layout(document, regular, bold, source.getFileName().toString())) {
            layout.overview(result, found.size());
            layout.matches(result, found);
        }
        addFooters(document, regular);
    }

    /** Сохраняет через временный файл, оставляя предыдущий отчёт целым при ошибке. */
    private void saveAtomic(PDDocument document, Path destination) throws IOException {
        Path temporary = Files.createTempFile(destination.getParent(), ".text-report-", ".pdf");
        try {
            document.save(temporary.toFile());
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temporary); }
    }

    /** Загружает встраиваемый шрифт с кириллицей из ресурсов приложения. */
    private static PDType0Font loadFont(PDDocument document, String name) throws IOException {
        try (InputStream stream = ReportWriter.class.getResourceAsStream("/fonts/" + name)) {
            if (stream == null) throw new IOException("Не найден встроенный шрифт отчёта: " + name);
            return PDType0Font.load(document, stream, true);
        }
    }

    /** Заменяет управляющие и отсутствующие в шрифте символы безопасным представлением. */
    private static String clean(String text, PDType0Font font) throws IOException {
        StringBuilder safe = new StringBuilder();
        for (int point : text.codePoints().toArray()) {
            if (Character.isISOControl(point)) safe.append(' ');
            else {
                String symbol = new String(Character.toChars(point));
                try {
                    font.encode(symbol);
                    safe.append(symbol);
                } catch (IllegalArgumentException e) {
                    safe.append('?');
                }
            }
        }
        return safe.toString();
    }

    /** Измеряет строку в единицах PDF для переноса и выравнивания. */
    private static float textWidth(String text, PDType0Font font, float size) throws IOException {
        return font.getStringWidth(text) / 1000 * size;
    }

    /** Выводит текст по координатам, отсчитываемым от верхнего края страницы. */
    private static void text(PDPageContentStream stream, String value, float x, float baseline,
                             PDType0Font font, float size, Color color) throws IOException {
        stream.beginText();
        stream.setFont(font, size);
        stream.setNonStrokingColor(color);
        stream.newLineAtOffset(x, PDRectangle.A4.getHeight() - baseline);
        stream.showText(clean(value, font));
        stream.endText();
    }

    /** Рисует прямоугольник с заливкой в координатах макета. */
    private static void rectangle(PDPageContentStream stream, float x, float top, float width,
                                  float height, Color color) throws IOException {
        stream.setNonStrokingColor(color);
        stream.addRect(x, PDRectangle.A4.getHeight() - top - height, width, height);
        stream.fill();
    }

    /** Переносит текст по словам и разбивает слишком длинные непрерывные фрагменты. */
    private static List<String> wrap(String value, PDType0Font font, float size, float width) throws IOException {
        String safe = clean(value, font).trim();
        List<String> lines = new ArrayList<>();
        String current = "";
        for (String word : safe.split("\\s+")) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (textWidth(candidate, font, size) <= width) { current = candidate; continue; }
            if (!current.isEmpty()) { lines.add(current); current = ""; }
            while (textWidth(word, font, size) > width) {
                int end = 0;
                while (end < word.length()) {
                    int next = word.offsetByCodePoints(end, 1);
                    if (end > 0 && textWidth(word.substring(0, next), font, size) > width) break;
                    end = next;
                }
                lines.add(word.substring(0, end));
                word = word.substring(end);
            }
            current = word;
        }
        if (!current.isEmpty()) lines.add(current);
        if (lines.isEmpty()) lines.add("");
        return lines;
    }

    /** Добавляет пояснение формул и номера страниц ко всему документу. */
    private static void addFooters(PDDocument document, PDType0Font font) throws IOException {
        for (int index = 0; index < document.getNumberOfPages(); index++) {
            PDPage page = document.getPage(index);
            try (PDPageContentStream stream = new PDPageContentStream(document, page,
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                float height = PDRectangle.A4.getHeight();
                rectangle(stream, MARGIN, height - 47, WIDTH, 0.5f, LINE);
                text(stream, "Процент слова = вхождения / число слов × 100 %. Записи учитываются независимо.",
                        MARGIN, height - 31, font, 7.3f, MUTED);
                text(stream, "Многоточие: поиск по началу слова. Доля тематики не является вероятностью ответа.",
                        MARGIN, height - 18, font, 7.1f, MUTED);
                String counter = "Стр. " + (index + 1) + " / " + document.getNumberOfPages();
                text(stream, counter, MARGIN + WIDTH - textWidth(counter, font, 8), height - 18, font, 8, MUTED);
            }
        }
    }

    /** Управляет размещением блоков и переносом строк PDF-отчёта. */
    private static class Layout implements AutoCloseable {
        private final PDDocument document;
        private final PDType0Font regular;
        private final PDType0Font bold;
        private final String filename;
        private PDPageContentStream stream;
        private float y;
        private final float[] columns = {MARGIN, MARGIN + 218, MARGIN + 346, MARGIN + 422, MARGIN + WIDTH};

        /** Связывает макет с документом, шрифтами и именем исходного файла. */
        Layout(PDDocument document, PDType0Font regular, PDType0Font bold, String filename) {
            this.document = document;
            this.regular = regular;
            this.bold = bold;
            this.filename = filename;
        }

        /** Закрывает предыдущую страницу и создаёт заголовок следующей. */
        private void newPage(String title, float size) throws IOException {
            if (stream != null) stream.close();
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = MARGIN;
            text(stream, title, MARGIN, y + size, bold, size, BLUE);
            y += size + 13;
            paragraph("Файл: " + filename, regular, 9, 13, MUTED);
        }

        /** Выводит абзац с автоматическим переносом строк. */
        private void paragraph(String value, PDType0Font font, float size, float leading, Color color) throws IOException {
            for (String line : wrap(value, font, size, WIDTH)) {
                text(stream, line, MARGIN, y + size, font, size, color);
                y += leading;
            }
        }

        /** Добавляет сведения о документе, итоговые счётчики и диаграмму тематик. */
        void overview(AnalysisResult result, int foundCount) throws IOException {
            newPage("Результаты анализа текста", 20);
            paragraph("Создано: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")), regular, 8, 12, MUTED);
            y += 10;
            summary(result, foundCount);
            topicDistribution(result);
        }

        /** Рисует карточку результата, числа слов и найденных записей. */
        private void summary(AnalysisResult result, int foundCount) throws IOException {
            List<String> topic = wrap(result.getTopicName(), bold, 13, WIDTH - 24);
            float height = topic.size() * 17 + 32;
            rectangle(stream, MARGIN, y, WIDTH, height, PALE);
            for (int index = 0; index < topic.size(); index++) {
                text(stream, topic.get(index), MARGIN + 12, y + 20 + index * 17, bold, 13, BLUE);
            }
            text(stream, "Слов: " + result.getWordCount() + "     Совпадений: " + result.getMatchCount()
                    + "     Найденных записей: " + foundCount, MARGIN + 12, y + height - 10, regular, 9, TEXT);
            y += height + 17;
        }

        /** Выбирает найденные тематики и размещает строки диаграммы. */
        private void topicDistribution(AnalysisResult result) throws IOException {
            text(stream, "Распределение тематик", MARGIN, y + 13, bold, 13, TEXT);
            text(stream, "Доля всех совпадений, % (число вхождений)", MARGIN, y + 27, regular, 8.5f, MUTED);
            y += 37;
            List<Topic> topics = Arrays.stream(Topic.values()).filter(t -> result.getTotal(t) > 0)
                    .sorted(Comparator.comparingInt((Topic t) -> result.getTotal(t)).reversed()).toList();
            if (topics.isEmpty()) paragraph("Словарных совпадений нет. Тематика не определена.", regular, 10, 17, MUTED);
            for (Topic topic : topics) topicBar(result, topic);
            y += 14;
        }

        /** Рисует одну горизонтальную полосу с процентом и числом вхождений. */
        private void topicBar(AnalysisResult result, Topic topic) throws IOException {
            float barX = MARGIN + 150;
            float width = WIDTH - 245;
            text(stream, topic.getTitle(), MARGIN, y + 12, regular, 9, TEXT);
            rectangle(stream, barX, y + 3, width, 10, PALE);
            rectangle(stream, barX, y + 3, Math.max(1, (float) (width * result.getShare(topic) / 100)), 10, BLUE);
            String amount = String.format(RUSSIAN, "%.2f %% (%d)", result.getShare(topic), result.getTotal(topic));
            right(amount, MARGIN + WIDTH, y + 12, regular, 8.5f, TEXT);
            y += 23;
        }

        /** Выводит найденные записи либо сообщение об отсутствии совпадений. */
        void matches(AnalysisResult result, List<AnalysisResult.Entry> found) throws IOException {
            text(stream, "Найденные слова и выражения", MARGIN, y + 13, bold, 13, TEXT);
            y += 22;
            if (found.isEmpty()) {
                paragraph("Найденных слов и выражений нет.", regular, 10, 16, MUTED);
                return;
            }
            tableHeader();
            for (int row = 0; row < found.size(); row++) drawEntry(found.get(row), result, row);
        }

        /** Рисует названия четырёх колонок таблицы. */
        private void tableHeader() throws IOException {
            rectangle(stream, MARGIN, y, WIDTH, 22, PALE);
            text(stream, "Слово или выражение", columns[0] + 8, y + 14, bold, 8.5f, TEXT);
            text(stream, "Тематика", columns[1] + 8, y + 14, bold, 8.5f, TEXT);
            right("Вхождения", columns[3] - 8, y + 14, bold, 8.5f, TEXT);
            right("% от слов", columns[4] - 8, y + 14, bold, 8.5f, TEXT);
            y += 22;
        }

        /** Открывает страницу продолжения и повторяет заголовки колонок. */
        private void continuation() throws IOException {
            newPage("Найденные слова и выражения (продолжение)", 14);
            y += 10;
            tableHeader();
        }

        /** Рисует одну найденную запись, перенося длинные строки между страницами. */
        private void drawEntry(AnalysisResult.Entry entry, AnalysisResult result, int row) throws IOException {
            List<String> expression = wrap(entry.getExpression().replace("*", "…"), regular, 9, columns[1] - columns[0] - 16);
            List<String> topic = wrap(entry.getTopic().getTitle(), regular, 9, columns[2] - columns[1] - 16);
            int lines = Math.max(expression.size(), topic.size());
            int offset = 0;
            while (offset < lines) {
                int take = Math.min(lines - offset, rowCapacity(lines, offset));
                drawSegment(entry, result, row, expression, topic, offset, take);
                offset += take;
                if (offset < lines) continuation();
            }
        }

        /** Возвращает число строк, помещающихся на странице, и при необходимости переносит запись. */
        private int rowCapacity(int lines, int offset) throws IOException {
            int capacity = Math.max(0, (int) ((BOTTOM - y - 6) / 12));
            if (capacity == 0 || (offset == 0 && lines > capacity && lines <= 45)) {
                continuation();
                capacity = Math.max(1, (int) ((BOTTOM - y - 6) / 12));
            }
            return capacity;
        }

        /** Рисует доступную часть записи на текущей странице. */
        private void drawSegment(AnalysisResult.Entry entry, AnalysisResult result, int row,
                                 List<String> expression, List<String> topic, int offset, int take) throws IOException {
            float height = take * 12 + 6;
            if (row % 2 == 1) rectangle(stream, MARGIN, y, WIDTH, height, new Color(248, 250, 253));
            for (int index = 0; index < take; index++) {
                int line = offset + index;
                if (line < expression.size()) text(stream, expression.get(line), columns[0] + 8, y + 12 + index * 12, regular, 9, TEXT);
                if (line < topic.size()) text(stream, topic.get(line), columns[1] + 8, y + 12 + index * 12, regular, 9, TEXT);
            }
            if (offset == 0) entryCounts(entry, result);
            rectangle(stream, MARGIN, y + height - 0.35f, WIDTH, 0.35f, LINE);
            y += height;
        }

        /** Выводит число вхождений и процент только в первой части записи. */
        private void entryCounts(AnalysisResult.Entry entry, AnalysisResult result) throws IOException {
            right(Integer.toString(entry.getCount()), columns[3] - 8, y + 12, regular, 9, TEXT);
            right(String.format(RUSSIAN, "%.2f", result.getWordPercent(entry.getCount())), columns[4] - 8, y + 12, regular, 9, TEXT);
        }

        /** Выравнивает строку по правому краю заданной колонки. */
        private void right(String value, float edge, float baseline, PDType0Font font, float size, Color color) throws IOException {
            text(stream, value, edge - textWidth(value, font, size), baseline, font, size, color);
        }

        /** Закрывает поток содержимого последней страницы. */
        @Override public void close() throws IOException { if (stream != null) stream.close(); }
    }
}
