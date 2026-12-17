package scenario;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Хранит положение игрока в одной партии для обоих интерфейсов. */
final class GameEngine {
    /** Журнал переходов партии. */
    private static final Logger LOG = LogManager.getLogger(GameEngine.class);
    /** Исходная карта переходов. */
    private final Scenario story;
    /** Текущий узел. */
    private SceneNode current;

    /**
     * Устанавливает начальную позицию.
     * @param story проверенный сценарий
     */
    GameEngine(Scenario story) {
        this.story = story;
        current = story.nodes().get(story.start());
        LOG.info("Начало: {}", story.title());
    }

    /** Возвращает текущий узел без перехода.
     * @return видимая игроку сцена */
    SceneNode current() {
        return current;
    }

    /**
     * Выполняет один разрешённый переход.
     * @param number номер кнопки от единицы
     * @throws IllegalArgumentException при недоступном выборе
     */
    void choose(int number) {
        if (number < 1 || number > current.choices().size()) {
            throw new IllegalArgumentException("Нет такого действия");
        }
        Choice choice = current.choices().get(number - 1);
        current = story.nodes().get(choice.target());
        if (current.ending()) {
            LOG.info("Финал {}: {}", story.title(), current.id());
        }
    }

    /** Фиксирует выход до финала. */
    void leave() {
        if (!current.ending()) {
            LOG.info("Прервано: {} в {}", story.title(), current.id());
        }
    }
}
