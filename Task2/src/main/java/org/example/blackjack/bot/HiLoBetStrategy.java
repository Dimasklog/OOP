package org.example.blackjack.bot;

import org.example.blackjack.model.Money;

import java.math.BigDecimal;

/**
 * Стратегия изменения ставки по системе Хай-Лоу.
 */
public class HiLoBetStrategy implements BettingStrategy {

    private final Money baseBet;
    private final HiLoCounter counter;

    /**
     * Создает стратегию ставок Хай-Лоу.
     *
     * @param baseBet базовая ставка
     * @param counter счетчик карт
     * @throws IllegalArgumentException если базовая ставка null, не больше нуля или счетчик null
     */
    public HiLoBetStrategy(Money baseBet, HiLoCounter counter) {
        if (baseBet == null) {
            throw new IllegalArgumentException("base bet must not be null");
        }
        if (baseBet.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("base bet must be positive");
        }
        if (counter == null) {
            throw new IllegalArgumentException("counter must not be null");
        }

        this.baseBet = baseBet;
        this.counter = counter;
    }

    /**
     * Определяет размер ставки на основании
     * нормализованного счета и баланса игрока.
     *
     * @param balance текущий баланс игрока
     * @return выбранная ставка или ноль, если средств меньше базовой ставки
     * @throws IllegalArgumentException если баланс null
     * @throws IllegalStateException если башмак пуст
     */
    @Override
    public Money chooseBet(Money balance) {
        if (balance == null) {
            throw new IllegalArgumentException("balance must not be null");
        }

        if (balance.amount().compareTo(baseBet.amount()) < 0){
            return new Money(BigDecimal.ZERO);
        }

        double trueCount = counter.getTrueCount();

        int multiplier = getMultiplier(trueCount);

        Money bet = baseBet.multiply(BigDecimal.valueOf(multiplier));

        while (bet.amount().compareTo(balance.amount()) > 0) {
            multiplier--;
            bet = baseBet.multiply(BigDecimal.valueOf(multiplier));
        }

        return bet;
    }

    private int getMultiplier(double trueCount) {
        if (trueCount < 1){
            return 1;
        }
        if (trueCount < 2){
            return 2;
        }
        if (trueCount < 3){
            return 3;
        }
        if (trueCount < 4){
            return 4;
        }

        return 5;
    }
}