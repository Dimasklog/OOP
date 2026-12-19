package org.example.blackjack.bot;

import org.example.blackjack.model.Money;

import java.math.BigDecimal;

/**
 * Стратегия фиксированной ставки.
 */
public class FixedBetStrategy implements BettingStrategy {

    private final Money bet;

    /**
     * Создает стратегию фиксированной ставки.
     *
     * @param bet фиксированная ставка
     * @throws IllegalArgumentException если ставка null или не больше нуля
     */
    public FixedBetStrategy(Money bet) {
        if (bet == null) {
            throw new IllegalArgumentException("bet must not be null");
        }
        if (bet.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("bet must be positive");
        }

        this.bet = bet;
    }

    /**
     * Определяет размер фиксированной ставки.
     *
     * @param balance текущий баланс игрока
     * @return фиксированная ставка или ноль, если средств недостаточно
     * @throws IllegalArgumentException если баланс null
     */
    @Override
    public Money chooseBet(Money balance) {
        if (balance == null) {
            throw new IllegalArgumentException("balance must not be null");
        }

        if (balance.amount().compareTo(bet.amount()) < 0) {
            return new Money(BigDecimal.ZERO);
        }

        return bet;
    }
}