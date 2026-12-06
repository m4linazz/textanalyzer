package ru.coursework.analyzer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/** Определяет тематику по независимым вхождениям словарных записей. */
public class TextAnalyzer {
    private static final Logger LOGGER = LogManager.getLogger(TextAnalyzer.class);
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+(?:\\+\\+|#)?");

    /** Создаёт анализатор без состояния между проверками. */
    public TextAnalyzer() { }

    /** Приводит Unicode, регистр и букву ё к единому виду для сравнения. */
    public static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
    }

    /** Подсчитывает слова и вхождения всех записей из переданных словарей. */
    public AnalysisResult analyze(String text, Map<Topic, List<Keyword>> dictionaries) {
        List<String[]> sentences = Arrays.stream(normalize(text).split("[.!?;\\r\\n]+"))
                .map(this::words).toList();
        int wordCount = sentences.stream().mapToInt(sentence -> sentence.length).sum();
        List<AnalysisResult.Entry> entries = Arrays.stream(Topic.values())
                .flatMap(topic -> dictionaries.getOrDefault(topic, List.of()).stream()
                        .map(keyword -> entry(topic, keyword, sentences))).toList();
        AnalysisResult result = new AnalysisResult(wordCount, entries);
        LOGGER.info("Анализ завершён: слов={}, совпадений={}, тематика={}", wordCount, result.getMatchCount(), result.getTopicName());
        return result;
    }

    /** Выделяет слова одного предложения, сохраняя C++ и C# как отдельные имена. */
    private String[] words(String sentence) {
        return WORD.matcher(sentence).results().map(MatchResult::group).toArray(String[]::new);
    }

    /** Суммирует вхождения одной записи по всем предложениям. */
    private AnalysisResult.Entry entry(Topic topic, Keyword keyword, List<String[]> sentences) {
        int count = sentences.stream().mapToInt(keyword::count).sum();
        return new AnalysisResult.Entry(topic, keyword.getExpression(), count);
    }
}
