package scenario;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Одноразовый разбор файла UTF-8. Ошибка не оставляет данных для следующего разбора. */
final class ScenarioParser {
    /** Верхняя граница входного файла в байтах. */
    private static final int LIMIT = 1024 * 1024;
    /** Уже собранные сцены текущего файла. */
    private final Map<String, SceneNode> nodes = new HashMap<>();
    /** Переходы текущей сцены. */
    private final List<Choice> choices = new ArrayList<>();
    /** Последовательные строки TEXT. */
    private final StringBuilder text = new StringBuilder();
    /** Название истории. */
    private String title;
    /** Ключ входа. */
    private String start;
    /** Ключ незавершённой сцены. */
    private String id;
    /** Запрет переходов в END. */
    private boolean ending;

    /** Создаёт изолированное состояние для {@link #parse(Path)}. */
    private ScenarioParser() {}

    /**
     * Ограничивает чтение до декодирования, сохраняя проверку при росте файла.
     * @param file источник истории
     * @return проверенная модель
     * @throws IOException при сбое чтения или неверном UTF-8
     * @throws IllegalArgumentException при ошибке формата или графа
     */
    static Scenario parse(Path file) throws IOException {
        try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] data = in.readNBytes(LIMIT + 1);
            if (data.length > LIMIT) {
                throw new IllegalArgumentException("Размер файла превышает 1 МиБ");
            }
            String body = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
            return new ScenarioParser().read(body.replaceFirst("^\uFEFF", ""));
        }
    }

    /**
     * Завершает последнюю сцену даже без перевода строки в конце.
     * @param body текст без начального BOM
     * @return история с проверенными переходами
     */
    private Scenario read(String body) {
        int number = 0;
        var lines = body.lines().iterator();
        while (lines.hasNext()) {
            String line = lines.next();
            number++;
            try {
                accept(line.strip());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Строка " + number + ": " + ex.getMessage(), ex);
            }
        }
        finish();
        if (title == null || start == null) {
            throw new IllegalArgumentException("Нужны TITLE и START");
        }
        return new Scenario(title, start, nodes);
    }

    /**
     * Разделяет ключ и значение по первому знаку равенства.
     * @param line строка без крайних пробелов
     */
    private void accept(String line) {
        if (line.isEmpty() || line.startsWith("#")) {
            return;
        }
        int eq = line.indexOf('=');
        if (eq < 1) {
            throw new IllegalArgumentException("Ожидается КЛЮЧ=значение");
        }
        String key = line.substring(0, eq).strip().toUpperCase(Locale.ROOT);
        String value = line.substring(eq + 1).strip();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Пустое значение " + key);
        }
        switch (key) {
            case "TITLE" -> title = unique(title, key, value);
            case "START" -> start = unique(start, key, value);
            case "SCENE", "END" -> {
                finish();
                id = value;
                ending = key.equals("END");
            }
            case "TEXT", "CHOICE" -> detail(key, value);
            default -> throw new IllegalArgumentException("Неизвестная директива " + key);
        }
    }

    /**
     * Проверяет однократное объявление заголовка.
     * @param previous предыдущее значение
     * @param key директива
     * @param value новый текст
     * @return значение при первом объявлении
     */
    private String unique(String previous, String key, String value) {
        if (previous != null) {
            throw new IllegalArgumentException("Повтор " + key);
        }
        return value;
    }

    /**
     * Собирает описание или разбирает подпись и цель перехода.
     * @param key TEXT либо CHOICE
     * @param value данные строки
     */
    private void detail(String key, String value) {
        if (id == null) {
            throw new IllegalArgumentException(key + " вне сцены");
        }
        if (key.equals("TEXT")) {
            text.append(value).append('\n');
            return;
        }
        String[] parts = value.split("->", 2);
        if (ending || parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalArgumentException("Недопустимый CHOICE в " + id);
        }
        choices.add(new Choice(parts[0].strip(), parts[1].strip()));
    }

    /** Фиксирует текущий узел и освобождает буферы для следующего. */
    private void finish() {
        if (id == null) {
            return;
        }
        if (text.isEmpty() || (!ending && choices.isEmpty())) {
            throw new IllegalArgumentException("Проверьте TEXT и варианты CHOICE у " + id);
        }
        var node = new SceneNode(id, text.toString().strip(), ending, choices);
        if (nodes.putIfAbsent(id, node) != null) {
            throw new IllegalArgumentException("Повтор сцены " + id);
        }
        choices.clear();
        text.setLength(0);
    }
}
