package ru.coursework.analyzer;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;
import org.apache.logging.log4j.LogManager;

/** Создаёт главное окно JavaFX и подключает общую таблицу стилей. */
public class AnalyzerApplication extends Application {
    /** Создаёт точку входа графического интерфейса JavaFX. */
    public AnalyzerApplication() { }

    /** Показывает главное окно и ограничивает его размер рабочей областью экрана. */
    @Override public void start(Stage stage) {
        MainView view = new MainView(stage);
        Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> view.showError(error));
        var screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(view, Math.min(1200, screen.getWidth() - 30), Math.min(860, screen.getHeight() - 30));
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        stage.setTitle("Анализатор тематики текста");
        stage.setMinWidth(980);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.show();
        LogManager.getLogger(getClass()).info("Окно JavaFX открыто");
    }
}
