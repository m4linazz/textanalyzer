package ru.coursework.analyzer;

/** Шесть тематик задания и имена соответствующих словарей. */
public enum Topic {
    MEDICINE("Медицинский", "medicine.txt"),
    HISTORY("Исторический", "history.txt"),
    PROGRAMMING("Программирование", "programming.txt"),
    NETWORKS("Сети", "networks.txt"),
    CRYPTOGRAPHY("Криптография", "cryptography.txt"),
    FINANCE("Финансы", "finance.txt");

    private final String title;
    private final String fileName;

    /** Связывает отображаемое название тематики с файлом словаря. */
    Topic(String title, String fileName) {
        this.title = title;
        this.fileName = fileName;
    }

    /** Возвращает название для интерфейса и отчёта. */
    public String getTitle() { return title; }
    /** Возвращает имя внешнего и встроенного файла словаря. */
    public String getFileName() { return fileName; }

    /** Возвращает понятное название в списках выбора тематики. */
    @Override
    public String toString() { return title; }
}
