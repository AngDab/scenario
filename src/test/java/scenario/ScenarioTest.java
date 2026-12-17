package scenario;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Scanner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class ScenarioTest {
    @TempDir Path temp;
    private static final String VALID = """
            TITLE=Test
            START=a
            SCENE=a
            TEXT=Start
            CHOICE=Finish -> b
            END=b
            TEXT=Done
            """;

    private Scenario parse(String body) throws IOException {
        return ScenarioParser.parse(Files.writeString(temp.resolve("a.txt"), body));
    }

    @Test
    void choiceKeepsTarget() {
        assertEquals("b", new Choice("Go", "b").target());
    }

    @Test
    void nodeIsImmutable() throws IOException {
        var node = parse(VALID).nodes().get("a");
        assertEquals("Finish", node.choices().get(0).text());
        assertThrows(UnsupportedOperationException.class, () -> node.choices().clear());
    }

    @Test
    void endingHasNoOptions() throws IOException {
        var node = parse(VALID).nodes().get("b");
        assertTrue(node.ending());
        assertTrue(node.choices().isEmpty());
    }

    @Test
    void lookup() throws IOException {
        assertNull(parse(VALID).nodes().get("missing"));
    }

    @Test
    void bom() throws IOException {
        assertEquals("Test", parse("\ufeff" + VALID).title());
    }

    @Test
    void commentAndLines() throws IOException {
        var story = parse(VALID.replace("TEXT=Start", "TEXT=А\n# note\nTEXT=Б"));
        assertEquals("А\nБ", story.nodes().get("a").text());
    }

    @ParameterizedTest
    @ValueSource(strings = {"TITLE=Test", "START=a", "SCENE=a", "END=b", "TEXT=Start",
            "CHOICE=Finish -> b", "TEXT=Done", "-> b", "Finish", "TITLE", "Test"})
    void missingParts(String part) {
        assertThrows(IllegalArgumentException.class, () -> parse(VALID.replace(part, "")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TITLE=Another", "START=a", "CHOICE=x -> a", "BROKEN", "X=4",
            "SCENE=", "TEXT= ", "END=b\nTEXT=Another", "SCENE=a\nTEXT=z\nCHOICE=y -> b"})
    void invalidSuffix(String extra) {
        assertThrows(IllegalArgumentException.class, () -> parse(VALID + extra));
    }

    @Test
    void onlyEnd() {
        assertThrows(IllegalArgumentException.class,
                () -> parse("TITLE=OnlyEnd\nSTART=finish\nEND=finish\nTEXT=Done"));
    }

    @Test
    void wrongStart() {
        assertThrows(IllegalArgumentException.class, () -> parse(VALID.replace("START=a", "START=c")));
    }

    @Test
    void dangling() {
        assertThrows(IllegalArgumentException.class, () -> parse(VALID.replace("-> b", "-> c")));
    }

    @Test
    void closedLoopAlongsideExit() {
        String body = VALID.replace("END=b", "CHOICE=x -> c\nSCENE=c\nTEXT=c\nCHOICE=y -> c\nEND=b");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> parse(body))
                .getMessage().contains("Нет пути"));
    }

    @Test
    void allowedReturn() throws IOException {
        var game = new GameEngine(parse(VALID.replace("END=b", "CHOICE=Back -> a\nEND=b")));
        game.choose(2);
        assertEquals("a", game.current().id());
        game.choose(1);
        assertTrue(game.current().ending());
        assertThrows(IllegalArgumentException.class, () -> game.choose(1));
    }

    @Test
    void invalidMoveKeepsPosition() throws IOException {
        var game = new GameEngine(parse(VALID));
        assertThrows(IllegalArgumentException.class, () -> game.choose(-1));
        assertEquals("a", game.current().id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "буквы", "-1", "3", "1.5", "!", "999999999999999"})
    void retry(String invalid) {
        assertEquals(2, App.readChoice(new Scanner(invalid + "\n?\n2\n"), 2));
    }

    @Test
    void eof() {
        assertEquals(0, App.readChoice(new Scanner("bad"), 2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1", ""})
    void consoleStopsAtBoundary(String input) throws IOException {
        var scanner = new Scanner(input.isEmpty() ? "" : input + "\nnext");
        App.play(scanner, parse(VALID));
        if (input.isEmpty()) {
            assertFalse(scanner.hasNextLine());
        } else {
            assertEquals("next", scanner.nextLine());
        }
    }

    @Test
    void createAndReload() throws IOException {
        Path dir = temp.resolve("новая папка");
        assertTrue(Catalog.load(dir).stories().isEmpty());
        Files.writeString(dir.resolve("first.TXT"), VALID);
        assertEquals(1, Catalog.load(temp).stories().size());
    }

    @Test
    void fileInsteadOfDirectory() throws IOException {
        assertFalse(Catalog.load(Files.createFile(temp.resolve("file"))).warnings().isEmpty());
    }

    @Test
    void isolateAndSort() throws IOException {
        Files.writeString(temp.resolve("first.txt"), VALID);
        Files.writeString(temp.resolve("second.txt"), VALID.replace("Test", "Alpha"));
        Files.write(temp.resolve("bad.txt"), new byte[]{(byte) 255});
        Files.write(temp.resolve("big.txt"), new byte[1048577]);
        Files.createFile(temp.resolve("empty.txt"));
        Files.createFile(temp.resolve("skip.png"));
        var result = Catalog.load(temp);
        assertEquals(3, result.warnings().size());
        assertEquals(List.of("Alpha", "Test"), result.stories().stream().map(Scenario::title).toList());
    }

    @ParameterizedTest
    @CsvSource({"bunker,16,5", "expedition,14,4"})
    void allFinals(String name, int scenes, int endings) throws IOException {
        Scenario story = ScenarioParser.parse(Path.of("scenarios", name + ".txt"));
        assertEquals(endings, story.endings());
        assertEquals(scenes, story.nodes().size() - endings);
        var queue = new ArrayDeque<String>();
        var seen = new HashSet<String>();
        queue.add(story.start());
        while (!queue.isEmpty()) {
            String id = queue.remove();
            if (seen.add(id)) {
                story.nodes().get(id).choices().forEach(choice -> queue.add(choice.target()));
            }
        }
        assertEquals(story.nodes().keySet(), seen);
    }

    @ParameterizedTest
    @CsvSource({"221211,end_radio_saved,аккумулятор из шкафа", "12121,end_flare_hero,из ящика"})
    void equipment(String steps, String end, String label) throws IOException {
        var game = new GameEngine(ScenarioParser.parse(Path.of("scenarios/expedition.txt")));
        for (int i = 0; i < steps.length(); i++) {
            int move = steps.charAt(i) - '0';
            if (i == steps.length() - 1) {
                assertTrue(game.current().choices().get(move - 1).text().contains(label));
            }
            game.choose(move);
        }
        assertEquals(end, game.current().id());
    }
}
