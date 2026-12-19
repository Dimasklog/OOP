package org.example.blackjack.bot;

import org.example.blackjack.model.Money;

/**
 * Стратегия определения размера ставки.
 */
public interface BettingStrategy {

    /**
     * Определяет размер ставки с учетом баланса игрока.
     *
     * @param balance текущий баланс игрока
     * @return размер ставки или ноль, если игрок не может сделать ставку
     * @throws IllegalArgumentException если баланс null
     */
    Money chooseBet(Money balance);
}