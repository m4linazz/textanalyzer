package ru.coursework.analyzer;

import javafx.application.Application;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.nio.file.Path;

/** Запускает JavaFX-интерфейс или консольную проверку документа. */
public final class Main {
    /** Запрещает создание экземпляров служебного класса. */
    private Main() { }

    /** Настраивает журнал и выбирает графический или консольный режим. */
    public static void main(String[] args) {
        AppPaths.configureLogging();
        Logger logger = LogManager.getLogger(Main.class);
        logger.info("Запуск анализатора текста, Java {}", System.getProperty("java.version"));
        if (args.length > 0) {
            int code = runCommand(args);
            if (code != 0) System.exit(code);
            return;
        }
        try {
            Application.launch(AnalyzerApplication.class, args);
        } catch (RuntimeException | LinkageError e) {
            logger.error("Не удалось запустить интерфейс JavaFX", e);
            System.err.println("Не удалось запустить интерфейс. Подробности находятся в logs/analyzer.log.");
            System.exit(1);
        }
    }

    /** Выполняет консольный анализ; возвращает 0 при успехе и 1 при ошибке. */
    static int runCommand(String[] args) {
        Logger logger = LogManager.getLogger(Main.class);
        if (args.length == 1 && args[0].equals("--help")) {
            System.out.println("Окно программы: java -jar TextTopicAnalyzer.jar");
            System.out.println("Анализ файла: java -jar TextTopicAnalyzer.jar --analyze файл [--pdf отчёт.pdf]");
            return 0;
        }
        if ((args.length != 2 && args.length != 4) || !args[0].equals("--analyze")
                || (args.length == 4 && !args[2].equals("--pdf"))) {
            logger.error("Некорректные аргументы запуска. Используйте --help.");
            return 1;
        }
        try {
            analyzeFile(args);
            return 0;
        } catch (Exception e) {
            logger.error("Ошибка консольного анализа: {}", e.getMessage(), e);
            return 1;
        }
    }

    /** Читает один документ, выводит результат и при необходимости создаёт PDF. */
    private static void analyzeFile(String[] args) throws Exception {
        Path source = Path.of(args[1]);
        String text = new TextReader().read(source);
        AnalysisResult result = new TextAnalyzer().analyze(text, new DictionaryLoader().load());
        System.out.println(result.getTopicName());
        System.out.println("Слов: " + result.getWordCount() + "; совпадений: " + result.getMatchCount());
        if (args.length == 4) new ReportWriter().write(Path.of(args[3]), source, result);
    }
}
