package org.example.blackjack.bot;

import org.example.blackjack.model.Card;
import org.example.blackjack.model.TableRules;
import org.example.blackjack.model.enums.ActionType;
import org.example.blackjack.model.enums.HandStatus;
import org.example.blackjack.model.view.HandView;

import java.util.Set;

/**
 * Информация, доступная боту для выбора игрового действия.
 *
 * @param hand текущая рука игрока
 * @param dealerCard открытая карта дилера
 * @param availableActions доступные действия
 * @param rules правила игрового стола
 */
public record BotContext(HandView hand, Card dealerCard, Set<ActionType> availableActions, TableRules rules) {

    /**
     * Создает контекст для принятия решения ботом.
     *
     * @param hand текущая рука игрока
     * @param dealerCard открытая карта дилера
     * @param availableActions доступные действия
     * @param rules правила игрового стола
     * @throws IllegalArgumentException если один из параметров null, рука неактивна, содержит меньше двух карт или нет доступных действий
     * @throws NullPointerException если множество содержит null
     */
    public BotContext {
        if (hand == null) {
            throw new IllegalArgumentException("hand must not be null");
        }
        if (dealerCard == null) {
            throw new IllegalArgumentException("dealer card must not be null");
        }
        if (availableActions == null || availableActions.isEmpty()) {
            throw new IllegalArgumentException("available actions must not be null or empty");
        }
        if (rules == null) {
            throw new IllegalArgumentException("rules must not be null");
        }
        if (hand.status() != HandStatus.ACTIVE) {
            throw new IllegalArgumentException("hand must be active");
        }
        if (hand.cards().size() < 2) {
            throw new IllegalArgumentException("hand must have at least two cards");
        }

        availableActions = Set.copyOf(availableActions);
    }
}