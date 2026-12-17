package scenario;

import java.util.List;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Главное окно. Сцены меняются в одной прокручиваемой области. */
public final class StoryWindow extends Application {
    /** Содержимое открытого экрана. */
    private final VBox page = new VBox(14);
    /** Область длинных описаний и кнопок. */
    private final ScrollPane scroll = new ScrollPane(page);
    /** Активная партия либо null в меню. */
    private GameEngine game;

    /** Конструктор для загрузчика JavaFX. */
    public StoryWindow() {}

    /** Передаёт управление потоку JavaFX. */
    static void open() {
        launch(StoryWindow.class);
    }

    /** Настраивает размер, оформление и первое чтение каталога. */
    @Override
    public void start(Stage stage) {
        page.setPadding(new Insets(30));
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        Scene scene = new Scene(scroll, 790, 560);
        scene.getStylesheets().add(getClass().getResource("/story.css").toExternalForm());
        stage.setTitle("Сценарии");
        stage.setMinWidth(400);
        stage.setMinHeight(350);
        stage.setScene(scene);
        menu();
        stage.show();
    }

    /** Завершает открытую партию при закрытии окна. */
    @Override
    public void stop() {
        if (game != null) {
            game.leave();
        }
    }

    /**
     * Размещает абзац с заданной ролью.
     * @param text надпись с переносами
     * @param style роль в таблице стилей
     */
    private void label(String text, String style) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add(style);
        page.getChildren().add(label);
    }

    /**
     * Привязывает действие к кнопке.
     * @param text текст команды
     * @param action обработчик нажатия
     * @return кнопка для настройки доступности
     */
    private Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setWrapText(true);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> action.run());
        page.getChildren().add(button);
        return button;
    }

    /** Повторно читает каталог и показывает причины отказа под списком. */
    private void menu() {
        stop();
        game = null;
        page.getChildren().clear();
        scroll.setVvalue(0);
        label("Выберите историю", "title");
        Catalog catalog = Catalog.load(App.ROOT);
        List<Scenario> stories = catalog.stories();
        ListView<String> list = new ListView<>();
        list.getItems().addAll(stories.stream().map(Scenario::title).toList());
        list.setPlaceholder(new Label("Добавьте файлы TXT в scenarios"));
        list.setPrefHeight(162);
        page.getChildren().add(list);
        list.getSelectionModel().selectFirst();
        Button start = button("Начать", () ->
            begin(stories.get(list.getSelectionModel().getSelectedIndex())));
        start.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        button("Обновить список", this::menu).getStyleClass().add("secondary");
        catalog.warnings().forEach(message -> label(message, "warning"));
    }

    /**
     * Начинает партию со стартового узла.
     * @param story выбранная история для новой партии
     */
    private void begin(Scenario story) {
        game = new GameEngine(story);
        show(story);
    }

    /**
     * Строит команды только для текущей вершины.
     * @param story история, которую можно начать повторно
     */
    private void show(Scenario story) {
        page.getChildren().clear();
        scroll.setVvalue(0);
        SceneNode node = game.current();
        label(story.title(), "title");
        label(node.text(), "description");
        if (node.ending()) {
            label("Конец истории", "finish");
            button("Пройти ещё раз", () -> begin(story));
        }
        for (int i = 0; i < node.choices().size(); i++) {
            int number = i + 1;
            button(node.choices().get(i).text(), () -> {
                game.choose(number);
                show(story);
            });
        }
        button("В главное меню", this::menu).getStyleClass().add("secondary");
    }
}
