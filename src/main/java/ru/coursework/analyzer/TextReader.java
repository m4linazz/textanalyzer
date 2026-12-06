package ru.coursework.analyzer;

import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Читает TXT и документы Word, преобразуя ошибки формата в IOException. */
public class TextReader {
    private static final Logger LOGGER = LogManager.getLogger(TextReader.class);

    /** Создаёт обработчик поддерживаемых форматов документов. */
    public TextReader() { }

    /** Проверяет файл и извлекает текст в зависимости от его расширения. */
    public String read(Path path) throws IOException {
        LOGGER.info("Чтение документа: {}", path.toAbsolutePath());
        if (!Files.isRegularFile(path)) throw new IOException("Файл не найден: " + path);
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".txt")) return readTxt(path);
        try (InputStream input = Files.newInputStream(path)) {
            if (name.endsWith(".docx")) {
                try (XWPFDocument document = new XWPFDocument(input);
                     XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
                    return extractor.getText();
                }
            }
            if (name.endsWith(".doc")) {
                try (WordExtractor extractor = new WordExtractor(input)) {
                    return extractor.getText();
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("Не удалось прочитать документ. Проверьте формат и защиту паролем.", e);
        }
        throw new IOException("Поддерживаются только TXT, DOC и DOCX.");
    }

    /** Распознаёт UTF-8, UTF-16 с BOM и резервную кодировку Windows-1251. */
    private String readTxt(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        if (bytes.length >= 2 && ((bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE)
                || (bytes[0] == (byte) 0xFE && bytes[1] == (byte) 0xFF))) {
            return new String(bytes, StandardCharsets.UTF_16);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes))
                    .toString().replaceFirst("^\uFEFF", "");
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1251"));
        }
    }
}
