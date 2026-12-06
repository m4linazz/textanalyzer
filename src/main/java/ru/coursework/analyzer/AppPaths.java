package ru.coursework.analyzer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Находит файлы проекта независимо от рабочей папки запуска. */
public final class AppPaths {
    /** Запрещает создание экземпляров служебного класса. */
    private AppPaths() { }

    /** Возвращает папку проекта возле JAR или папку открытого Gradle-проекта. */
    public static Path projectDirectory() {
        Path working = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        if (isProject(working)) return working;
        try {
            Path code = Path.of(AppPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path directory = Files.isDirectory(code) ? code : code.getParent();
            while (directory != null) {
                if (isProject(directory)) return directory;
                directory = directory.getParent();
            }
        } catch (Exception ignored) {
            // Резервный путь нужен при запуске из нестандартного загрузчика классов.
        }
        return working;
    }

    /** Проверяет наличие внешних словарей в выбранной папке. */
    private static boolean isProject(Path directory) {
        return Files.isDirectory(directory.resolve("dictionaries"));
    }

    /** Возвращает папку демонстрационных документов. */
    public static Path examplesDirectory() {
        return projectDirectory().resolve("examples");
    }

    /** Выбирает доступную папку журнала до инициализации Log4j. */
    public static void configureLogging() {
        Path directory = projectDirectory().resolve("logs");
        try {
            Files.createDirectories(directory);
            if (!Files.isWritable(directory)) throw new IOException("Папка недоступна для записи");
        } catch (IOException | SecurityException e) {
            directory = Path.of(System.getProperty("java.io.tmpdir"), "TextTopicAnalyzer", "logs");
        }
        System.setProperty("analyzer.logDir", directory.toAbsolutePath().toString());
    }
}
