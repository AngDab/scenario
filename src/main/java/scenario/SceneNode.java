package scenario;

import java.util.List;

/**
 * Эпизод с вариантами в порядке файла.
 * @param id ключ сцены
 * @param text описание
 * @param ending признак END
 * @param choices доступные переходы
 */
record SceneNode(String id, String text, boolean ending, List<Choice> choices) {
    /** Фиксирует список до перехода анализатора к новой сцене. */
    SceneNode {
        choices = List.copyOf(choices);
    }
}
