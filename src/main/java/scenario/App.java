package scenario;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Точка запуска и консольный интерфейс. */
public final class App {
    /** Внешние сценарии относительно рабочего каталога. */
    static final Path ROOT = Path.of("scenarios");
    /** События процесса. */
    private static final Logger LOG = LogManager.getLogger(App.class);

    /** Создание экземпляра для запуска не требуется. */
    private App() {}

    /**
     * Выбирает оконный либо консольный режим.
     * @param args флаг --gui открывает окно JavaFX
     */
    public static void main(String[] args) {
        Charset output = Charset.forName(System.getProperty("scenario.encoding", "UTF-8"));
        System.setOut(new java.io.PrintStream(System.out, true, output));
        LOG.info("Запуск менеджера");
        try {
            if (List.of(args).contains("--gui")) {
                StoryWindow.open();
            } else {
                menu(new Scanner(System.in, StandardCharsets.UTF_8));
            }
        } catch (RuntimeException | LinkageError error) {
            System.err.println("Ошибка запуска. Проверьте версию Java и содержимое lib.");
            LOG.error("Сбой приложения", error);
        } finally {
            LOG.info("Завершение приложения");
        }
    }

    /**
     * Обновляет список при каждом возврате.
     * @param input общий источник команд
     */
    private static void menu(Scanner input) {
        while (true) {
            Catalog catalog = Catalog.load(ROOT);
            System.out.println("Менеджер интерактивных сценариев");
            catalog.warnings().forEach(System.out::println);
            List<Scenario> stories = catalog.stories();
            if (stories.isEmpty()) {
                System.out.println("Нет доступных сценариев. Добавьте TXT в scenarios.");
            }
            for (int i = 0; i < stories.size(); i++) {
                System.out.println((i + 1) + ". " + stories.get(i).title());
            }
            System.out.println((stories.size() + 1) + ". Обновить список");
            System.out.println("0. Выход");
            int selected = readChoice(input, stories.size() + 1);
            if (selected == 0) {
                return;
            }
            if (selected <= stories.size()) {
                play(input, stories.get(selected - 1));
            }
        }
    }

    /**
     * Ведёт партию до выхода или финала.
     * @param input команды игрока
     * @param story выбранная история
     */
    static void play(Scanner input, Scenario story) {
        GameEngine game = new GameEngine(story);
        System.out.println(story.title());
        while (!game.current().ending()) {
            SceneNode node = game.current();
            System.out.println(node.text());
            for (int i = 0; i < node.choices().size(); i++) {
                System.out.println((i + 1) + ". " + node.choices().get(i).text());
            }
            System.out.println("0. В главное меню");
            int choice = readChoice(input, node.choices().size());
            if (choice == 0) {
                game.leave();
                return;
            }
            game.choose(choice);
        }
        System.out.println(game.current().text());
        System.out.println("Конец истории.");
    }

    /**
     * При пустом потоке действует как выход через ноль.
     * @param input построчный источник
     * @param max верхняя граница включительно
     * @return номер команды
     */
    static int readChoice(Scanner input, int max) {
        while (input.hasNextLine()) {
            String line = input.nextLine().strip();
            if (line.matches("[0-9]{1,9}")) {
                int value = Integer.parseInt(line);
                if (value <= max) {
                    return value;
                }
            }
            System.out.println("Введите целое число от 0 до " + max + ".");
        }
        return 0;
    }
}


