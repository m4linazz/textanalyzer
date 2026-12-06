package ru.coursework.analyzer;

import java.util.Arrays;
import java.util.stream.IntStream;

/** Слово или соседняя фраза; звёздочка задаёт совпадение по началу слова. */
public class Keyword {
    private final String expression;
    private final String[] parts;

    /** Проверяет запись и сохраняет её нормализованные части. */
    public Keyword(String expression) {
        this.expression = expression;
        parts = TextAnalyzer.normalize(expression).split("\\s+");
        if (Arrays.stream(parts).anyMatch(part -> !part.matches("[\\p{L}\\p{N}]+(?:\\+\\+|#)?\\*?"))) {
            throw new IllegalArgumentException("Неверная запись в словаре: " + expression);
        }
    }

    /** Возвращает запись в том виде, в котором она хранится в словаре. */
    public String getExpression() { return expression; }

    /** Считает все вхождения записи внутри одного предложения. */
    public int count(String[] words) {
        return (int) IntStream.rangeClosed(0, words.length - parts.length)
                .filter(start -> matchesAt(words, start)).count();
    }

    /** Проверяет соседние слова начиная с указанной позиции. */
    private boolean matchesAt(String[] words, int start) {
        return IntStream.range(0, parts.length).allMatch(offset -> matchesPart(parts[offset], words[start + offset]));
    }

    /** Сравнивает целое слово либо его начало, если запись оканчивается звёздочкой. */
    private boolean matchesPart(String part, String word) {
        return part.endsWith("*") ? word.startsWith(part.substring(0, part.length() - 1)) : word.equals(part);
    }
}
