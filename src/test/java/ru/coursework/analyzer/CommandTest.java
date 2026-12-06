package ru.coursework.analyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Проверяет консольные пути запуска и обработку ошибочных аргументов. */
class CommandTest {
    @TempDir Path directory;

    @Test void analyzesFileAndWritesPdf() throws Exception {
        Path input = directory.resolve("input.txt");
        Path output = directory.resolve("report.pdf");
        Files.writeString(input, "Пациент обратился к врачу. Диагноз и лечение.");
        assertEquals(0, Main.runCommand(new String[]{"--analyze", input.toString(), "--pdf", output.toString()}));
        assertTrue(Files.size(output) > 1000);
    }

    @Test void preservesSourceWhenOutputIsTheSameFile() throws Exception {
        Path input = directory.resolve("source.txt");
        String original = "Пациент обратился к врачу.";
        Files.writeString(input, original);
        assertEquals(1, Main.runCommand(new String[]{"--analyze", input.toString(), "--pdf", input.toString()}));
        assertEquals(original, Files.readString(input));
    }

    @Test void reportsInvalidArgumentsAndMissingFilesWithoutThrowing() {
        assertEquals(1, Main.runCommand(new String[]{"--unknown"}));
        assertEquals(1, Main.runCommand(new String[]{"--analyze", directory.resolve("missing.txt").toString()}));
        assertEquals(0, Main.runCommand(new String[]{"--help"}));
    }
}
