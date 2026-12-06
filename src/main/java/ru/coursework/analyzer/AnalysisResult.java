package ru.coursework.analyzer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Неизменяемый результат: число слов, записи и суммы по тематикам. */
public class AnalysisResult {
    /** Число вхождений одной проверенной словарной записи. */
    public static class Entry {
        private final Topic topic;
        private final String expression;
        private final int count;

        /** Сохраняет тематику, выражение и количество найденных вхождений. */
        public Entry(Topic topic, String expression, int count) {
            this.topic = topic;
            this.expression = expression;
            this.count = count;
        }

        /** Возвращает тематику словаря, которому принадлежит запись. */
        public Topic getTopic() { return topic; }
        /** Возвращает проверенное слово или выражение. */
        public String getExpression() { return expression; }
        /** Возвращает число вхождений записи в документ. */
        public int getCount() { return count; }
    }

    private final int wordCount;
    private final List<Entry> entries;
    private final Map<Topic, Integer> totals = new EnumMap<>(Topic.class);

    /** Копирует записи и вычисляет суммы вхождений по шести тематикам. */
    public AnalysisResult(int wordCount, List<Entry> entries) {
        this.wordCount = wordCount;
        this.entries = new ArrayList<>(entries);
        for (Topic topic : Topic.values()) totals.put(topic, 0);
        for (Entry entry : entries) totals.merge(entry.getTopic(), entry.getCount(), Integer::sum);
    }

    /** Возвращает общее число выделенных слов документа. */
    public int getWordCount() { return wordCount; }
    /** Возвращает неизменяемую копию проверенных записей, включая нулевые. */
    public List<Entry> getEntries() { return List.copyOf(entries); }
    /** Возвращает число совпадений выбранной тематики. */
    public int getTotal(Topic topic) { return totals.get(topic); }
    /** Возвращает сумму совпадений по всем тематикам. */
    public int getMatchCount() { return totals.values().stream().mapToInt(Integer::intValue).sum(); }

    /** Вычисляет долю тематики среди всех словарных совпадений в процентах. */
    public double getShare(Topic topic) {
        return getMatchCount() == 0 ? 0 : 100.0 * getTotal(topic) / getMatchCount();
    }

    /** Вычисляет отношение количества вхождений к числу слов документа. */
    public double getWordPercent(int count) {
        return wordCount == 0 ? 0 : 100.0 * count / wordCount;
    }

    /** Определяет лидирующую тематику, равенство лидеров или отсутствие совпадений. */
    public String getTopicName() {
        int maximum = totals.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        if (maximum == 0) return "Тематика не определена";
        List<Topic> leaders = new ArrayList<>();
        for (Topic topic : Topic.values()) {
            if (getTotal(topic) == maximum) leaders.add(topic);
        }
        String names = leaders.stream().map(Topic::getTitle).collect(Collectors.joining(", "));
        return leaders.size() == 1 ? names : "Смешанный текст: " + names;
    }
}
