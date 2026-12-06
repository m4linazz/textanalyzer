package ru.coursework.analyzer;

import org.junit.jupiter.api.Test;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AnalyzerTest {
    @TempDir
    Path temporary;

    private Map<Topic, List<Keyword>> dictionary(String... expressions) {
        Map<Topic, List<Keyword>> map = new EnumMap<>(Topic.class);
        for (Topic topic : Topic.values()) map.put(topic, new ArrayList<>());
        for (String expression : expressions) map.get(Topic.MEDICINE).add(new Keyword(expression));
        return map;
    }

    @Test
    void countsFormsWholeWordsAndRepeatedPhrases() {
        AnalysisResult result = new TextAnalyzer().analyze(
                "Пациент пациента пациентами. Открытый ключ, открытого ключа. Ключник.",
                dictionary("пациент*", "открыт* ключ*", "ключ"));
        assertEquals(3, result.getEntries().get(0).getCount());
        assertEquals(2, result.getEntries().get(1).getCount());
        assertEquals(1, result.getEntries().get(2).getCount());
        assertEquals(8, result.getWordCount());
        assertEquals(100.0, result.getShare(Topic.MEDICINE));
    }

    @Test
    void normalizesCaseYoAndRecognizesProgrammingNames() {
        AnalysisResult result = new TextAnalyzer().analyze("СЧЁТ счёт C++ C# Java Javascript",
                dictionary("счет", "c++", "c#", "java"));
        assertEquals(List.of(2, 1, 1, 1), result.getEntries().stream().map(AnalysisResult.Entry::getCount).toList());
        assertEquals(6, result.getWordCount());
    }

    @Test
    void phrasesDoNotCrossSentencesOrSkipWords() {
        AnalysisResult result = new TextAnalyzer().analyze(
                "Открытый. Ключ. Открытый чужой ключ. Открытого ключа.", dictionary("открыт* ключ*"));
        assertEquals(1, result.getMatchCount());
    }

    @Test
    void calculatesSharesAndHandlesTies() {
        Map<Topic, List<Keyword>> map = dictionary("пациент*");
        map.get(Topic.FINANCE).add(new Keyword("кредит*"));
        AnalysisResult result = new TextAnalyzer().analyze("Пациент пациента кредит", map);
        assertEquals(200.0 / 3, result.getShare(Topic.MEDICINE), 0.00001);
        assertEquals("Медицинский", result.getTopicName());
        assertTrue(new TextAnalyzer().analyze("Пациент кредит", map).getTopicName().startsWith("Смешанный"));
        assertEquals("Тематика не определена", new TextAnalyzer().analyze("Снег", map).getTopicName());
        assertEquals(0, new TextAnalyzer().analyze("", map).getWordPercent(0));
    }

    @Test
    void classifiesAllSixExampleTexts() throws Exception {
        Map<Topic, List<Keyword>> map = new DictionaryLoader().load();
        for (Topic topic : Topic.values()) {
            String text = new TextReader().read(Path.of("examples", topic.getFileName()));
            assertEquals(topic.getTitle(), new TextAnalyzer().analyze(text, map).getTopicName(), topic.name());
        }
    }

    @Test
    void classifiesTextsWithExpandedVocabulary() throws Exception {
        Map<Topic, List<Keyword>> map = new DictionaryLoader().load();
        Map<Topic, String> samples = Map.of(
                Topic.MEDICINE, "Эндоскопия, биопсия и гастроскопия. Обнаружены лейкоциты и эритроциты. Назначены анальгетики.",
                Topic.HISTORY, "Вавилон и Месопотамия. Вассалы подчинялись сеньорам. Сведения об опричнине и земском соборе.",
                Topic.PROGRAMMING, "Инициализация переменной, присваивание и перегрузка методов. Используются дженерики и лямбды.",
                Topic.NETWORKS, "OSPF и BGP применяются для динамической маршрутизации. Используются SNMP и мониторинг сети.",
                Topic.CRYPTOGRAPHY, "Используются HMAC и Argon2. Предусмотрены ротация ключей и аутентифицированное шифрование.",
                Topic.FINANCE, "Эмитент объявил купонный доход. Брокер выполняет клиринг и факторинг.");
        for (Map.Entry<Topic, String> sample : samples.entrySet()) {
            assertEquals(sample.getKey().getTitle(), new TextAnalyzer().analyze(sample.getValue(), map).getTopicName());
        }
        assertEquals("Тематика не определена",
                new TextAnalyzer().analyze("Метод исследования опирается на известный алгоритм.", map).getTopicName());
    }

    @Test
    void readsTxtEncodingsAndBom() throws Exception {
        for (Charset encoding : List.of(StandardCharsets.UTF_8, Charset.forName("windows-1251"),
                StandardCharsets.UTF_16, StandardCharsets.UTF_16LE)) {
            String text = "Пациент и лечение";
            Path path = temporary.resolve(encoding.name() + ".txt");
            Files.writeString(path, encoding == StandardCharsets.UTF_16LE ? "\uFEFF" + text : text, encoding);
            assertEquals(text, new TextReader().read(path));
        }
        Path bom = temporary.resolve("bom.txt");
        Files.writeString(bom, "\uFEFFВрач");
        assertEquals("Врач", new TextReader().read(bom));
    }

    @Test
    void readsRealDocAndDocx() throws Exception {
        for (String extension : List.of("doc", "docx")) {
            String text = new TextReader().read(Path.of("examples", "medicine." + extension));
            assertTrue(text.contains("Пациент"));
            assertEquals("Медицинский", new TextAnalyzer().analyze(text, new DictionaryLoader().load()).getTopicName());
        }
    }

    @Test
    void exportsOnePdfWithChartAndOnlyPositiveEntries() throws Exception {
        AnalysisResult result = new TextAnalyzer().analyze("Пациента", dictionary("пациент*", "врач*"));
        Path report = temporary.resolve("report.pdf");
        new ReportWriter().write(report, Path.of("Русский документ.txt"), result);
        try (PDDocument pdf = Loader.loadPDF(report.toFile())) {
            String text = new PDFTextStripper().getText(pdf);
            assertEquals(1, pdf.getNumberOfPages());
            assertTrue(text.contains("Распределение тематик"));
            assertTrue(text.contains("Найденные слова и выражения"));
            assertTrue(text.contains("Русский документ.txt"));
            assertTrue(text.contains("пациент…") || text.contains("пациент..."));
            assertTrue(text.contains("100,00"));
            assertFalse(text.contains("врач"));
            assertFalse(text.contains("Криптография"));
            for (org.apache.pdfbox.cos.COSName name : pdf.getPage(0).getResources().getFontNames()) {
                assertTrue(pdf.getPage(0).getResources().getFont(name).isEmbedded());
            }
        }
    }

    @Test
    void paginatesFoundEntriesAndRepeatsHeaders() throws Exception {
        List<AnalysisResult.Entry> entries = new ArrayList<>();
        for (int i = 0; i < 900; i++) {
            entries.add(new AnalysisResult.Entry(Topic.PROGRAMMING,
                    String.format("запись%03d", i), i < 125 ? 1 : 0));
        }
        Path report = temporary.resolve("many.pdf");
        new ReportWriter().write(report, Path.of("Длинное_название_документа_".repeat(6) + ".txt"), new AnalysisResult(1000, entries));
        try (PDDocument pdf = Loader.loadPDF(report.toFile())) {
            assertTrue(pdf.getNumberOfPages() >= 3);
            String text = new PDFTextStripper().getText(pdf);
            for (int i = 0; i < 900; i++) {
                assertEquals(i < 125, text.contains(String.format("запись%03d", i)));
            }
            for (int i = 1; i <= pdf.getNumberOfPages(); i++) {
                PDFTextStripper page = new PDFTextStripper();
                page.setStartPage(i);
                page.setEndPage(i);
                String pageText = page.getText(pdf);
                assertTrue(pageText.contains("Слово или выражение"));
                assertTrue(pageText.contains("Стр. " + i + " / " + pdf.getNumberOfPages()));
            }
        }
    }

    @Test
    void exportsNoMatchesWithoutZeroCountDictionary() throws Exception {
        AnalysisResult result = new TextAnalyzer().analyze("Снег за окном.", dictionary("пациент*", "врач*"));
        Path report = temporary.resolve("empty.pdf");
        new ReportWriter().write(report, Path.of("neutral.txt"), result);
        try (PDDocument pdf = Loader.loadPDF(report.toFile())) {
            String text = new PDFTextStripper().getText(pdf);
            assertEquals(1, pdf.getNumberOfPages());
            assertTrue(text.contains("Тематика не определена"));
            assertTrue(text.contains("Найденных слов и выражений нет"));
            assertFalse(text.contains("пациент"));
            assertFalse(text.contains("врач"));
        }
    }

    @Test
    void rejectsMissingUnsupportedAndBrokenFiles() throws Exception {
        assertThrows(java.io.IOException.class, () -> new TextReader().read(temporary.resolve("missing.txt")));
        for (String name : List.of("bad.doc", "bad.docx", "bad.pdf")) {
            Path path = temporary.resolve(name);
            Files.writeString(path, "Это не документ Word");
            assertThrows(java.io.IOException.class, () -> new TextReader().read(path));
        }
    }
}
