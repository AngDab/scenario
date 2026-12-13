import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public class ScenarioParser {
    // Ищем все .txt файлы в папке scenarios и во вложенных подпапках
    public List<File> findScenarioFiles(File rootDir) {
        List<File> result = new ArrayList<>();
        if (rootDir == null || !rootDir.exists() || !rootDir.isDirectory()) {
            return result;
        }
        collectTxtFiles(rootDir, result);
        return result;
    }

    private void collectTxtFiles(File folder, List<File> result) {
        File[] items = folder.listFiles();
        if (items == null) {
            return;
        }
        for (File item : items) {
            if (item.isDirectory()) {
                collectTxtFiles(item, result);
            } else if (item.isFile() && item.getName().toLowerCase().endsWith(".txt")) {
                result.add(item);
            }
        }
    }

    public Scenario parse(File file) throws IOException {
        List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        String title = null;
        String startSceneId = null;
        List<SceneNode> parsedNodes = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        String currentId = null;
        String currentText = null;
        boolean currentIsEnding = false;
        List<Choice> currentChoices = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).replace("\uFEFF", "").trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int eqIndex = line.indexOf('=');
            if (eqIndex <= 0) {
                throw new IllegalArgumentException(
                        "Ошибка разметки в строке " + (i + 1) + " файла " + file.getName());
            }
            String key = line.substring(0, eqIndex).trim().toUpperCase();
            String value = line.substring(eqIndex + 1).trim();

            if (key.equals("TITLE")) {
                if (title != null) {
                    throw new IllegalArgumentException(
                            "Повторный тег TITLE в строке " + (i + 1) + " файла " + file.getName());
                }
                title = value;
            } else if (key.equals("START")) {
                if (startSceneId != null) {
                    throw new IllegalArgumentException(
                            "Повторный тег START в строке " + (i + 1) + " файла " + file.getName());
                }
                startSceneId = value;
            } else if (key.equals("SCENE") || key.equals("END")) {
                if (currentId != null) {
                    parsedNodes.add(buildNode(
                            currentId, currentText, currentIsEnding, currentChoices, file.getName()));
                }
                if (!value.isEmpty() && !seenIds.add(value)) {
                    throw new IllegalArgumentException(
                            "Повторный идентификатор сцены " + value
                                    + " в строке " + (i + 1) + " файла " + file.getName());
                }
                currentId = value;
                currentText = "";
                currentIsEnding = key.equals("END");
                currentChoices = new ArrayList<>();
            } else if (key.equals("TEXT")) {
                if (currentId == null) {
                    throw new IllegalArgumentException(
                            "Поле TEXT встретилось до объявления сцены в файле " + file.getName());
                }
                if (currentText.isEmpty()) {
                    currentText = value;
                } else {
                    currentText = currentText + "\n" + value;
                }
            } else if (key.equals("CHOICE")) {
                if (currentId == null || currentIsEnding) {
                    throw new IllegalArgumentException(
                            "Некорректный вариант CHOICE в файле " + file.getName());
                }
                int arrowIndex = value.indexOf("->");
                if (arrowIndex <= 0) {
                    throw new IllegalArgumentException(
                            "В строке CHOICE не указан переход через -> в файле " + file.getName());
                }
                String choiceText = value.substring(0, arrowIndex).trim();
                String nextId = value.substring(arrowIndex + 2).trim();
                if (choiceText.isEmpty() || nextId.isEmpty()) {
                    throw new IllegalArgumentException(
                            "Пустой текст или переход в CHOICE в файле " + file.getName());
                }
                currentChoices.add(new Choice(choiceText, nextId));
            } else {
                throw new IllegalArgumentException(
                        "Неизвестный тег " + key + " в файле " + file.getName());
            }
        }

        if (currentId != null) {
            parsedNodes.add(buildNode(
                    currentId, currentText, currentIsEnding, currentChoices, file.getName()));
        }
        if (title == null || title.isEmpty()) {
            throw new IllegalArgumentException(
                    "Не указано название сценария TITLE в файле " + file.getName());
        }
        if (startSceneId == null || startSceneId.isEmpty()) {
            throw new IllegalArgumentException(
                    "Не указана стартовая сцена START в файле " + file.getName());
        }

        Scenario scenario = new Scenario(title, startSceneId);
        for (SceneNode node : parsedNodes) {
            scenario.addScene(node);
        }
        validateLinks(scenario, file.getName());
        return scenario;
    }

    private SceneNode buildNode(
            String id, String text, boolean isEnding, List<Choice> choices, String fileName) {
        if (id.isEmpty()) {
            throw new IllegalArgumentException("Пустой идентификатор сцены в файле " + fileName);
        }
        if (text == null || text.isEmpty()) {
            throw new IllegalArgumentException(
                    "У сцены " + id + " отсутствует описание TEXT в файле " + fileName);
        }
        if (!isEnding && choices.isEmpty()) {
            throw new IllegalArgumentException(
                    "У обычной сцены " + id + " нет вариантов выбора в файле " + fileName);
        }
        SceneNode node = new SceneNode(id, text, isEnding);
        for (Choice c : choices) {
            node.addChoice(c);
        }
        return node;
    }

    // Проверяем ссылки, наличие концовки и достижимость финала из каждой достижимой сцены
    private void validateLinks(Scenario scenario, String fileName) {
        String startId = scenario.getStartSceneId();
        if (scenario.getScene(startId) == null) {
            throw new IllegalArgumentException(
                    "Стартовая сцена " + startId + " не найдена в файле " + fileName);
        }

        Map<String, List<String>> reverseEdges = new HashMap<>();
        Set<String> canReachEnding = new HashSet<>();
        Queue<String> reverseQueue = new ArrayDeque<>();

        for (SceneNode node : scenario.getScenes().values()) {
            if (node.isEnding()) {
                canReachEnding.add(node.getId());
                reverseQueue.add(node.getId());
            }
            for (Choice choice : node.getChoices()) {
                String nextId = choice.getNextSceneId();
                if (scenario.getScene(nextId) == null) {
                    throw new IllegalArgumentException(
                            "Сцена " + node.getId()
                                    + " ссылается на несуществующий узел " + nextId
                                    + " в файле " + fileName);
                }
                reverseEdges
                        .computeIfAbsent(nextId, k -> new ArrayList<>())
                        .add(node.getId());
            }
        }

        if (canReachEnding.isEmpty()) {
            throw new IllegalArgumentException(
                    "В сценарии отсутствует финальная сцена END в файле " + fileName);
        }

        while (!reverseQueue.isEmpty()) {
            String current = reverseQueue.poll();
            for (String prev : reverseEdges.getOrDefault(current, List.of())) {
                if (canReachEnding.add(prev)) {
                    reverseQueue.add(prev);
                }
            }
        }

        Set<String> reachable = new HashSet<>();
        Queue<String> forwardQueue = new ArrayDeque<>();
        reachable.add(startId);
        forwardQueue.add(startId);

        while (!forwardQueue.isEmpty()) {
            SceneNode current = scenario.getScene(forwardQueue.poll());
            for (Choice choice : current.getChoices()) {
                String nextId = choice.getNextSceneId();
                if (reachable.add(nextId)) {
                    forwardQueue.add(nextId);
                }
            }
        }

        for (String id : reachable) {
            if (!canReachEnding.contains(id)) {
                throw new IllegalArgumentException(
                        "Из сцены " + id + " нет пути ни к одной концовке в файле " + fileName);
            }
        }
    }
}