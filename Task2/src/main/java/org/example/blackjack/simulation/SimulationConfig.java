package org.example.blackjack.simulation;

import org.example.blackjack.model.Money;
import org.example.blackjack.model.TableRules;

import java.math.BigDecimal;

/**
 * Настройки симуляции блэкджека.
 *
 * @param roundCount количество раздач
 * @param deckCount количество колод
 * @param baseBet базовая ставка
 * @param rules правила игрового стола
 * @param seed зерно генератора случайных чисел
 * @param useHiLo использовать ли стратегию ставок Хай-Лоу
 */
public record SimulationConfig(int roundCount, int deckCount, Money baseBet, TableRules rules, long seed, boolean useHiLo) {

    /**
     * Создает настройки симуляции.
     *
     * @throws IllegalArgumentException если количество раздач или колод недопустимо, ставка null или не положительна, либо правила null
     */
    public SimulationConfig {
        if (roundCount <= 0) {
            throw new IllegalArgumentException("round count must be positive");
        }

        if (deckCount <= 0 || deckCount > Integer.MAX_VALUE / 52) {
            throw new IllegalArgumentException("invalid deck count");
        }

        if (baseBet == null) {
            throw new IllegalArgumentException("base bet must not be null");
        }

        if (baseBet.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("base bet must be positive");
        }

        if (rules == null) {
            throw new IllegalArgumentException("rules must not be null");
        }
    }
}