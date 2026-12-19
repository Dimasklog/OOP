package org.example.blackjack.bot;

import org.example.blackjack.model.enums.ActionType;

import java.util.Set;

/**
 * Рекомендации базовой стратегии.
 * Каждая рекомендация содержит основное и запасное действие.
 */
public enum StrategyDecision {

    /** Взять карту. */
    HIT(ActionType.HIT, ActionType.STAND),

    /** Остановиться. */
    STAND(ActionType.STAND, ActionType.STAND),

    /** Удвоить ставку, иначе взять карту. */
    DOUBLE_HIT(ActionType.DOUBLE, ActionType.HIT),

    /** Удвоить ставку, иначе остановиться. */
    DOUBLE_STAND(ActionType.DOUBLE, ActionType.STAND),

    /** Сдаться, иначе взять карту. */
    SURRENDER_HIT(ActionType.SURRENDER, ActionType.HIT),

    /** Сдаться, иначе остановиться. */
    SURRENDER_STAND(ActionType.SURRENDER, ActionType.STAND);

    private final ActionType primary;
    private final ActionType fallback;

    StrategyDecision(ActionType primary, ActionType fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    /**
     * Выбирает доступное действие из рекомендации.
     *
     * @param availableActions доступные действия
     * @return выбранное действие
     * @throws IllegalArgumentException если множество действий null
     * @throws IllegalStateException если подходящего действия нет
     */
    public ActionType resolve(Set<ActionType> availableActions) {
        if (availableActions == null) {
            throw new IllegalArgumentException("available actions must not be null");
        }

        if (availableActions.contains(primary)) {
            return primary;
        }

        if (availableActions.contains(fallback)) {
            return fallback;
        }

        if (availableActions.contains(ActionType.STAND)) {
            return ActionType.STAND;
        }

        throw new IllegalStateException("no available action");
    }
}