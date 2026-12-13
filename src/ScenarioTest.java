import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Scanner;
import java.util.stream.Stream;

public class ScenarioTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("ScenarioManager Automated Tests");
        Path tempDir = Files.createTempDirectory("scenario_tests_");
        try {
            runTest("testChoiceModel", ScenarioTest::testChoiceModel);
            runTest("testSceneNodeAndChoices", ScenarioTest::testSceneNodeAndChoices);
            runTest("testEndingSceneNode", ScenarioTest::testEndingSceneNode);
            runTest("testScenarioLookup", ScenarioTest::testScenarioLookup);
            runTest("testParseValidScenarioWithBom", () -> testParseValidScenarioWithBom(tempDir));
            runTest("testParseMultilineTextAndComments", () -> testParseMultilineTextAndComments(tempDir));
            runTest("testRejectBrokenChoiceLink", () -> testRejectBrokenChoiceLink(tempDir));
            runTest("testRejectMissingStartScene", () -> testRejectMissingStartScene(tempDir));
            runTest("testRejectChoiceInEndingScene", () -> testRejectChoiceInEndingScene(tempDir));
            runTest("testRejectEmptyNonEndingScene", () -> testRejectEmptyNonEndingScene(tempDir));
            runTest("testGameEnginePlaythrough", () -> testGameEnginePlaythrough(tempDir));
            runTest("testGameEngineAbortWithZero", () -> testGameEngineAbortWithZero(tempDir));
            runTest("testRealProjectScenarios", ScenarioTest::testRealProjectScenarios);
        } finally {
            deleteRecursively(tempDir);
        }
        System.out.println("---------------------------------------");
        System.out.println("TOTAL: " + (passed + failed) + " tests, " + failed + " failures, 0 errors");
        if (failed > 0) {
            System.exit(1);
        }
    }

    @FunctionalInterface
    private interface TestCase {
        void execute() throws Exception;
    }

    private static void runTest(String name, TestCase testCase) {
        try {
            testCase.execute();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("[FAIL] " + name + " -> " + t.getMessage());
        }
    }

    private static void testChoiceModel() {
        Choice choice = new Choice("Открыть шлюз", "room_2");
        assertEquals("Открыть шлюз", choice.getText(), "Choice text mismatch");
        assertEquals("room_2", choice.getNextSceneId(), "Choice nextSceneId mismatch");
    }

    private static void testSceneNodeAndChoices() {
        SceneNode node = new SceneNode("s1", "Описание комнаты", false);
        node.addChoice(new Choice("Идти дальше", "s2"));
        assertEquals("s1", node.getId(), "Scene id mismatch");
        assertEquals("Описание комнаты", node.getDescription(), "Scene description mismatch");
        assertTrue(!node.isEnding(), "Scene must not be ending");
        assertEquals(1, node.getChoices().size(), "Expected 1 choice");
    }

    private static void testEndingSceneNode() {
        SceneNode end = new SceneNode("end_1", "Финал истории", true);
        assertTrue(end.isEnding(), "Expected ending flag to be true");
        assertTrue(end.getChoices().isEmpty(), "Ending scene must have no choices");
    }

    private static void testScenarioLookup() {
        Scenario scenario = new Scenario("Тестовый квест", "start");
        SceneNode start = new SceneNode("start", "Начало", true);
        scenario.addScene(start);
        assertEquals("Тестовый квест", scenario.getTitle(), "Scenario title mismatch");
        assertEquals("start", scenario.getStartSceneId(), "Start scene ID mismatch");
        assertTrue(scenario.getScene("start") == start, "Expected exact SceneNode instance");
        assertTrue(scenario.getScene("unknown") == null, "Expected null for unknown scene ID");
    }

    private static void testParseValidScenarioWithBom(Path dir) throws IOException {
        Path file = dir.resolve("bom_quest.txt");
        String content = "\uFEFFTITLE=Квест с BOM\n"
                + "START=s1\n"
                + "SCENE=s1\n"
                + "TEXT=Первая сцена\n"
                + "CHOICE=Завершить -> end\n"
                + "END=end\n"
                + "TEXT=Конец\n";
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        Scenario scenario = new ScenarioParser().parse(file.toFile());
        assertEquals("Квест с BOM", scenario.getTitle(), "BOM was not stripped properly");
        assertTrue(scenario.getScene("s1") != null, "Start scene s1 must exist");
    }

    private static void testParseMultilineTextAndComments(Path dir) throws IOException {
        Path file = dir.resolve("multiline.txt");
        String content = "# Комментарий в начале файла\n\n"
                + "TITLE=Многострочный тест\n"
                + "START=intro\n"
                + "SCENE=intro\n"
                + "TEXT=Первая строка описания.\n"
                + "TEXT=Вторая строка описания.\n"
                + "CHOICE=В финал -> finish\n"
                + "END=finish\n"
                + "TEXT=Победа!\n";
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        Scenario scenario = new ScenarioParser().parse(file.toFile());
        SceneNode intro = scenario.getScene("intro");
        assertTrue(intro.getDescription().contains("Первая строка описания."), "First TEXT line missing");
        assertTrue(intro.getDescription().contains("Вторая строка описания."), "Second TEXT line missing");
    }

    private static void testRejectBrokenChoiceLink(Path dir) throws IOException {
        Path file = dir.resolve("broken_test.txt");
        String content = "TITLE=Сломанный сценарий\n"
                + "START=s1\n"
                + "SCENE=s1\n"
                + "TEXT=Описание\n"
                + "CHOICE=В никуда -> missing_scene\n";
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        boolean threw = false;
        try {
            new ScenarioParser().parse(file.toFile());
        } catch (IllegalArgumentException e) {
            threw = e.getMessage() != null && e.getMessage().contains("missing_scene");
        }
        assertTrue(threw, "Parser must reject reference to missing_scene");
    }

    private static void testRejectMissingStartScene(Path dir) throws IOException {
        Path file = dir.resolve("missing_start.txt");
        String content = "TITLE=Неверный старт\n"
                + "START=non_existent\n"
                + "END=end\n"
                + "TEXT=Конец\n";
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        boolean threw = false;
        try {
            new ScenarioParser().parse(file.toFile());
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assertTrue(threw, "Parser must reject unknown START scene");
    }

    private static void testRejectChoiceInEndingScene(Path dir) throws IOException {
        Path file = dir.resolve("choice_in_end.txt");
        String content = "TITLE=Выбор в концовке\n"
                + "START=end\n"
                + "END=end\n"
                + "TEXT=Финал\n"
                + "CHOICE=Назад -> end\n";
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        boolean threw = false;
        try {
            new ScenarioParser().parse(file.toFile());
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assertTrue(threw, "Parser must reject CHOICE inside END scene");
    }

    private static void testRejectEmptyNonEndingScene(Path dir) throws IOException {
        Path file = dir.resolve("dead_end.txt");
        String content = "TITLE=Тупик\n"
                + "START=s1\n"
                + "SCENE=s1\n"
                + "TEXT=Обычная сцена без выбора\n";
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        boolean threw = false;
        try {
            new ScenarioParser().parse(file.toFile());
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assertTrue(threw, "Parser must reject non-ending scene without choices");
    }

    private static void testGameEnginePlaythrough(Path dir) throws IOException {
        Path file = dir.resolve("play.txt");
        String content = "TITLE=Тест прохождения\n"
                + "START=s1\n"
                + "SCENE=s1\n"
                + "TEXT=Вы перед развилкой\n"
                + "CHOICE=Пойти налево -> s2\n"
                + "END=s2\n"
                + "TEXT=Вы нашли выход\n";
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        Scenario scenario = new ScenarioParser().parse(file.toFile());
        String simulatedInput = "1\n";
        Scanner scanner = new Scanner(
                new ByteArrayInputStream(simulatedInput.getBytes(StandardCharsets.UTF_8)));
        PrintStream originalOut = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
            new GameEngine(scanner).runScenario(scenario);
        } finally {
            System.setOut(originalOut);
        }
        String output = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Вы перед развилкой"), "Start scene text not printed");
        assertTrue(output.contains("Вы нашли выход"), "Ending scene text not printed");
        assertTrue(output.contains("Конец истории."), "Ending message missing");
    }

    private static void testGameEngineAbortWithZero(Path dir) throws IOException {
        Path file = dir.resolve("abort.txt");
        String content = "TITLE=Тест выхода\n"
                + "START=s1\n"
                + "SCENE=s1\n"
                + "TEXT=Начальная комната\n"
                + "CHOICE=Дальше -> end\n"
                + "END=end\n"
                + "TEXT=Финал\n";
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        Scenario scenario = new ScenarioParser().parse(file.toFile());
        String simulatedInput = "0\n";
        Scanner scanner = new Scanner(
                new ByteArrayInputStream(simulatedInput.getBytes(StandardCharsets.UTF_8)));
        PrintStream originalOut = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
            new GameEngine(scanner).runScenario(scenario);
        } finally {
            System.setOut(originalOut);
        }
        String output = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Прохождение прервано."), "Expected abort message on input 0");
    }

    private static void testRealProjectScenarios() throws IOException {
        File dir = new File("scenarios");
        if (!dir.exists()) {
            dir = new File("..", "scenarios");
        }
        assertTrue(dir.isDirectory(), "Directory scenarios not found");
        ScenarioParser parser = new ScenarioParser();
        for (String name : new String[]{"bunker.txt", "expedition.txt"}) {
            File file = new File(dir, name);
            assertTrue(file.isFile(), "Scenario file not found: " + name);
            Scenario s = parser.parse(file);
            assertTrue(s.getScene(s.getStartSceneId()) != null, "Invalid start scene in " + name);
            int regularScenes = 0;
            int endingScenes = 0;
            for (SceneNode node : s.getScenes().values()) {
                if (node.isEnding()) {
                    endingScenes++;
                } else {
                    regularScenes++;
                }
            }
            assertTrue(regularScenes > 0, "No regular scenes in " + name);
            assertTrue(endingScenes > 0, "No ending scenes in " + name);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(
                    message + " (expected: " + expected + ", actual: " + actual + ")");
        }
    }

    private static void deleteRecursively(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }
}