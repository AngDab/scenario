import java.util.List;
import java.util.Scanner;

public class GameEngine {
    private Scanner scanner;

    public GameEngine(Scanner scanner) {
        this.scanner = scanner;
    }

    public void runScenario(Scenario scenario) {
        System.out.println();
        System.out.println("Сценарий: " + scenario.getTitle());
        String currentSceneId = scenario.getStartSceneId();

        while (true) {
            SceneNode currentScene = scenario.getScene(currentSceneId);
            if (currentScene == null) {
                System.out.println("Ошибка. Сцена с кодом " + currentSceneId + " не найдена.");
                break;
            }

            System.out.println();
            System.out.println(currentScene.getDescription());
            System.out.println();

            if (currentScene.isEnding()) {
                System.out.println("Конец истории.");
                break;
            }

            System.out.println("Варианты действий:");
            List<Choice> choices = currentScene.getChoices();
            for (int i = 0; i < choices.size(); i++) {
                System.out.println((i + 1) + ". " + choices.get(i).getText());
            }
            System.out.println("0. Выйти в главное меню");
            System.out.println();

            int selected = readUserChoice(choices.size());
            if (selected == 0) {
                System.out.println("Прохождение прервано.");
                break;
            }

            Choice chosen = choices.get(selected - 1);
            currentSceneId = chosen.getNextSceneId();
        }
    }

    private int readUserChoice(int maxOption) {
        while (true) {
            System.out.print("Ваш выбор: ");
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
                System.out.println("Некорректный ввод. Введите номер варианта цифрой.");
            }
        }
    }
}