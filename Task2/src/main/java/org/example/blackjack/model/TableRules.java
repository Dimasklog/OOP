package org.example.blackjack.model;

import java.math.BigDecimal;

/**
 * Правила игрового стола.
 *
 * @param blackjackMultiplier коэффициент выплаты за блэкджек с учетом возврата первоначальной ставки
 * @param hitSoft17 должен ли дилер брать карту на мягких 17 очках
 * @param surrenderAllowed разрешена ли сдача
 */
public record TableRules(BigDecimal blackjackMultiplier, boolean hitSoft17, boolean surrenderAllowed) {

    /**
     * Стандартные правила стола.
     * Выплата за блэкджек 3:2, дилер останавливается
     * на мягких 17 очках, сдача разрешена.
     */
    public static final TableRules DEFAULT = new TableRules(new BigDecimal("2.5"), false, true);

    /**
     * Создает правила игрового стола.
     *
     * @param blackjackMultiplier коэффициент выплаты за блэкджек
     * @param hitSoft17 должен ли дилер брать карту на мягких 17 очках
     * @param surrenderAllowed разрешена ли сдача
     * @throws IllegalArgumentException если коэффициент выплаты равен null или не больше единицы
     */
    public TableRules {
        if (blackjackMultiplier == null) {
            throw new IllegalArgumentException("blackjack multiplier must not be null");
        }
        if (blackjackMultiplier.compareTo(BigDecimal.ONE) <= 0) {
            throw new IllegalArgumentException("blackjack multiplier must be greater than one");
        }
        blackjackMultiplier = blackjackMultiplier.stripTrailingZeros();
    }
}