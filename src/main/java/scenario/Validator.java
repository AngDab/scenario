package scenario;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Проверяет структуру и наличие пути к финалу без рекурсивных вызовов. */
final class Validator {
    /** Все проверки используют только аргументы. */
    private Validator() {}

    /**
     * Сравнивает достижимость от старта с достижимостью от концовок по обратным дугам.
     * @param start ключ входа
     * @param nodes все вершины
     * @throws IllegalArgumentException если нарушены условия проходимости
     */
    static void check(String start, Map<String, SceneNode> nodes) {
        if (!nodes.containsKey(start)) {
            throw new IllegalArgumentException("Стартовая сцена не найдена: " + start);
        }
        if (nodes.get(start).ending()) {
            throw new IllegalArgumentException("Для старта нужна обычная сцена SCENE");
        }
        var ends = nodes.values().stream().filter(SceneNode::ending).map(SceneNode::id).toList();
        if (ends.isEmpty()) {
            throw new IllegalArgumentException("Отсутствует финал END");
        }
        Map<String, List<String>> forward = new HashMap<>();
        Map<String, List<String>> reverse = new HashMap<>();
        for (SceneNode node : nodes.values()) {
            var targets = node.choices().stream().map(Choice::target).toList();
            forward.put(node.id(), targets);
            for (String target : targets) {
                if (!nodes.containsKey(target)) {
                    throw new IllegalArgumentException(node.id() + ": нет сцены " + target);
                }
                reverse.computeIfAbsent(target, key -> new ArrayList<>()).add(node.id());
            }
        }
        Set<String> reachable = walk(List.of(start), forward);
        reachable.removeAll(walk(ends, reverse));
        if (!reachable.isEmpty()) {
            throw new IllegalArgumentException("Нет пути к финалу из " + reachable.iterator().next());
        }
    }

    /**
     * Каждый ключ попадает в очередь один раз.
     * @param roots начальные вершины
     * @param edges соседние вершины по выбранному направлению
     * @return множество посещённых ключей
     */
    private static Set<String> walk(Collection<String> roots, Map<String, List<String>> edges) {
        Set<String> seen = new HashSet<>(roots);
        var queue = new ArrayDeque<>(roots);
        while (!queue.isEmpty()) {
            for (String next : edges.getOrDefault(queue.remove(), List.of())) {
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return seen;
    }
}
