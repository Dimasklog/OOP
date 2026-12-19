package org.example.blackjack.bot;

import org.example.blackjack.model.Money;
import org.example.blackjack.model.PlayerId;
import org.example.blackjack.model.actions.*;
import org.example.blackjack.model.enums.ActionType;

/**
 * Бот для автоматической игры в блэкджек.
 * Использует стратегии выбора действия и размера ставки.
 */
public class BlackjackBot {

    private final PlayingStrategy playingStrategy;
    private final BettingStrategy bettingStrategy;

    /**
     * Создает бота с указанными стратегиями.
     *
     * @param playingStrategy стратегия игровых действий
     * @param bettingStrategy стратегия определения ставки
     * @throws IllegalArgumentException если одна из стратегий null
     */
    public BlackjackBot(PlayingStrategy playingStrategy, BettingStrategy bettingStrategy) {

        if (playingStrategy == null) {
            throw new IllegalArgumentException("playing strategy must not be null");
        }
        if (bettingStrategy == null) {
            throw new IllegalArgumentException("betting strategy must not be null");
        }

        this.playingStrategy = playingStrategy;
        this.bettingStrategy = bettingStrategy;
    }

    /**
     * Определяет размер ставки бота.
     *
     * @param balance текущий баланс игрока
     * @return размер ставки или ноль при недостатке средств
     * @throws IllegalArgumentException если баланс null
     */
    public Money chooseBet(Money balance) {
        if (balance == null) {
            throw new IllegalArgumentException("balance must not be null");
        }

        return bettingStrategy.chooseBet(balance);
    }

    /**
     * Выбирает и создает игровую команду.
     *
     * @param context текущая игровая ситуация
     * @param playerId идентификатор игрока
     * @param handIndex индекс текущей руки
     * @return выбранная игровая команда
     * @throws IllegalArgumentException если контекст или идентификатор null, либо индекс руки отрицательный
     */
    public GameAction chooseAction(BotContext context, PlayerId playerId, int handIndex) {
        if (context == null) {
            throw new IllegalArgumentException("context must not be null");
        }
        if (playerId == null) {
            throw new IllegalArgumentException("player id must not be null");
        }
        if (handIndex < 0) {
            throw new IllegalArgumentException("hand index must be non-negative");
        }

        ActionType action = playingStrategy.chooseAction(context);
        return switch (action) {
            case HIT -> new HitAction(playerId, handIndex);
            case STAND -> new StandAction(playerId, handIndex);
            case DOUBLE -> new DoubleAction(playerId, handIndex);
            case SPLIT -> new SplitAction(playerId, handIndex);
            case SURRENDER -> new SurrenderAction(playerId, handIndex);
        };
    }

    /**
     * Определяет решение бота о покупке страховки.
     * Бот всегда отказывается от страховки.
     *
     * @return false
     */
    public boolean chooseInsurance() {
        return false;
    }
}