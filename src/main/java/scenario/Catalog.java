package scenario;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Результат одного обхода без перехода по символическим ссылкам.
 * @param stories доступные истории
 * @param warnings причины пропусков
 */
record Catalog(List<Scenario> stories, List<String> warnings) {
    /** Журнал загрузки. */
    private static final Logger LOG = LogManager.getLogger(Catalog.class);

    /**
     * Создаёт отсутствующий каталог и изолирует ошибки отдельных файлов.
     * @param root каталог пользователя
     * @return отсортированный список и предупреждения
     */
    static Catalog load(Path root) {
        List<String> errors = new ArrayList<>();
        List<Scenario> stories = new ArrayList<>();
        var visitor = new Search(errors);
        try {
            Files.createDirectories(root);
            if (Files.isSymbolicLink(root)) {
                throw new IOException("Выберите обычный каталог");
            }
            Files.walkFileTree(root, visitor);
        } catch (IOException | SecurityException ex) {
            errors.add("Каталог недоступен: " + root);
            LOG.error("Ошибка обхода {}", root, ex);
        }
        for (Path file : visitor.files.stream().sorted().toList()) {
            try {
                stories.add(ScenarioParser.parse(file));
                LOG.info("Загружен {}", file);
            } catch (IllegalArgumentException ex) {
                errors.add(file + ": " + ex.getMessage());
            } catch (CharacterCodingException ex) {
                errors.add(file + ": неверная кодировка UTF-8");
            } catch (IOException | SecurityException ex) {
                errors.add(file + ": ошибка чтения");
                LOG.error("Не удалось прочитать {}", file, ex);
            }
        }
        errors.forEach(message -> LOG.warn("{}", message));
        LOG.info("Файлов TXT: {}, принято: {}", visitor.files.size(), stories.size());
        stories.sort(Comparator.comparing(Scenario::title, String.CASE_INSENSITIVE_ORDER));
        return new Catalog(List.copyOf(stories), List.copyOf(errors));
    }

    /** Сохраняет найденные пути при ошибке доступа к соседнему файлу. */
    private static final class Search extends SimpleFileVisitor<Path> {
        /** Обычные текстовые файлы. */
        private final List<Path> files = new ArrayList<>();
        /** Общая коллекция сообщений. */
        private final List<String> errors;

        /**
         * Подключает список ошибок текущего обхода.
         * @param errors сообщения для экрана выбора
         */
        Search(List<String> errors) {
            this.errors = errors;
        }

        /** Принимает только обычные файлы с расширением txt без учёта регистра. */
        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
            if (attrs.isRegularFile() && file.toString().toLowerCase(Locale.ROOT).endsWith(".txt")) {
                files.add(file);
            }
            return FileVisitResult.CONTINUE;
        }

        /** Пропускает недоступный путь и продолжает обход. */
        @Override
        public FileVisitResult visitFileFailed(Path file, IOException error) {
            errors.add(file + ": нет доступа");
            LOG.error("Ошибка доступа {}", file, error);
            return FileVisitResult.CONTINUE;
        }
    }
}
