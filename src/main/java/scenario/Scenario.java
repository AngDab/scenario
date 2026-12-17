package scenario;

import java.util.Map;

/**
 * Проверенная история с доступом к вершинам по ключу.
 * @param title имя истории
 * @param start точка входа
 * @param nodes таблица вершин
 */
record Scenario(String title, String start, Map<String, SceneNode> nodes) {
    /** Принимает только целостную карту, которую нельзя изменить после проверки. */
    Scenario {
        nodes = Map.copyOf(nodes);
        Validator.check(start, nodes);
    }

    /** Подсчитывает вершины END.
     * @return количество конечных вершин в файле */
    long endings() {
        return nodes.values().stream().filter(SceneNode::ending).count();
    }
}
