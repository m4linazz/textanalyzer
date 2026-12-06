package ru.coursework.analyzer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Загружает внешние словари, а при их отсутствии использует встроенные копии. */
public class DictionaryLoader {
    private static final Logger LOGGER = LogManager.getLogger(DictionaryLoader.class);

    /** Создаёт загрузчик словарей приложения. */
    public DictionaryLoader() { }

    /** Загружает шесть тематик и проверяет, что каждый словарь содержит записи. */
    public Map<Topic, List<Keyword>> load() throws IOException {
        Map<Topic, List<Keyword>> dictionaries = new EnumMap<>(Topic.class);
        for (Topic topic : Topic.values()) dictionaries.put(topic, loadTopic(topic));
        LOGGER.info("Словари загружены: тематик={}, записей={}", dictionaries.size(), dictionaries.values().stream().mapToInt(List::size).sum());
        return dictionaries;
    }

    /** Читает один словарь, удаляя комментарии, пустые строки и дубликаты. */
    private List<Keyword> loadTopic(Topic topic) throws IOException {
        try (InputStream stream = open(topic);
             BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            List<Keyword> words = reader.lines().map(line -> TextAnalyzer.normalize(line.replace("\uFEFF", "")))
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .distinct().map(Keyword::new).toList();
            if (words.isEmpty()) throw new IOException("Словарь пуст: " + topic.getFileName());
            return words;
        } catch (IllegalArgumentException | UncheckedIOException e) {
            throw new IOException(topic.getFileName() + ": " + e.getMessage(), e);
        }
    }

    /** Открывает внешний файл возле проекта либо одноимённый ресурс JAR. */
    private InputStream open(Topic topic) throws IOException {
        Path path = AppPaths.projectDirectory().resolve("dictionaries").resolve(topic.getFileName());
        if (Files.exists(path)) return Files.newInputStream(path);
        InputStream stream = getClass().getResourceAsStream("/dictionaries/" + topic.getFileName());
        if (stream == null) throw new IOException("Не найден словарь: " + topic.getFileName());
        return stream;
    }
}
