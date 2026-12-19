package org.example.blackjack.bot;

import org.example.blackjack.model.enums.ActionType;

/**
 * Стратегия выбора игрового действия.
 */
public interface PlayingStrategy {

    /**
     * Выбирает игровое действие на основании текущей ситуации.
     *
     * @param context информация о текущей игровой ситуации
     * @return выбранное доступное действие
     * @throws IllegalArgumentException если контекст null
     */
    ActionType chooseAction(BotContext context);
}