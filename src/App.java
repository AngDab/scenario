import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;

public class App {
    private static final String SCENARIOS_FOLDER = "scenarios";

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        ScenarioParser parser = new ScenarioParser();
        GameEngine engine = new GameEngine(scanner);

        while (true) {
            List<Scenario> scenarios = loadAllScenarios(parser);
            System.out.println();
            System.out.println("Менеджер интерактивных сценариев");
            System.out.println();

            if (scenarios.isEmpty()) {
                System.out.println("В папке " + SCENARIOS_FOLDER + " пока нет рабочих сценариев.");
                System.out.println("Добавьте файлы формата .txt и обновите список:");
                System.out.println("1. Обновить список файлов");
                System.out.println("0. Выход из программы");
            } else {
                System.out.println("Доступные сценарии для запуска:");
                for (int i = 0; i < scenarios.size(); i++) {
                    System.out.println((i + 1) + ". " + scenarios.get(i).getTitle());
                }
                System.out.println((scenarios.size() + 1) + ". Обновить список из папки");
                System.out.println("0. Выход из программы");
            }

            System.out.println();
            int maxChoice = scenarios.isEmpty() ? 1 : scenarios.size() + 1;
            int choice = readMenuChoice(scanner, maxChoice);

            if (choice == 0) {
                System.out.println("Работа программы завершена.");
                break;
            }
            if (scenarios.isEmpty() && choice == 1) {
                continue;
            }
            if (!scenarios.isEmpty() && choice == scenarios.size() + 1) {
                continue;
            }

            Scenario selectedScenario = scenarios.get(choice - 1);
            engine.runScenario(selectedScenario);
        }

        scanner.close();
    }

    private static File resolveScenariosFolder() {
        File direct = new File(SCENARIOS_FOLDER);
        if (direct.exists() && direct.isDirectory()) {
            return direct;
        }
        File parent = new File("..", SCENARIOS_FOLDER);
        if (parent.exists() && parent.isDirectory()) {
            try {
                return parent.getCanonicalFile();
            } catch (IOException e) {
                return parent;
            }
        }
        return direct;
    }

    private static List<Scenario> loadAllScenarios(ScenarioParser parser) {
        List<Scenario> loaded = new ArrayList<>();
        File dir = resolveScenariosFolder();
        if (!dir.exists()) {
            dir.mkdirs();
            return loaded;
        }
        List<File> files = parser.findScenarioFiles(dir);
        for (File file : files) {
            try {
                Scenario scenario = parser.parse(file);
                loaded.add(scenario);
            } catch (Exception e) {
                System.out.println(
                        "Ошибка загрузки файла " + file.getName() + ": " + e.getMessage());
            }
        }
        loaded.sort(Comparator.comparing(Scenario::getTitle, String.CASE_INSENSITIVE_ORDER));
        return loaded;
    }

    private static int readMenuChoice(Scanner scanner, int maxOption) {
        while (true) {
            System.out.print("Выберите пункт меню: ");
            if (!scanner.hasNextLine()) {
                System.out.println();
                return 0;
            }
            String input = scanner.nextLine().trim();
            try {
                int num = Integer.parseInt(input);
                if (num >= 0 && num <= maxOption) {
                    return num;
                }
                System.out.println("Введите число от 0 до " + maxOption + ".");
            } catch (NumberFormatException e) {
                System.out.println("Ошибка ввода. Укажите номер пункта цифрой.");
            }
        }
    }
}