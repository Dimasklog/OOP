package org.example;

import org.example.blackjack.model.Money;
import org.example.blackjack.model.TableRules;
import org.example.blackjack.model.enums.HandOutcome;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты правил игрового стола и выплат.
 */
class TableRulesTests {
    private final Money bet = money("10");
    private final TableRules rules =
            new TableRules(new BigDecimal("2.2"), true, false);

    /**
     * Проверка стандартных правил стола.
     */
    @Test
    void defaultRulesTest() {
        assertEquals(
                new TableRules(new BigDecimal("2.5"), false, true),
                TableRules.DEFAULT
        );
    }

    /**
     * Коэффициент выплаты не может быть null.
     */
    @Test
    void nullMultiplierTest() {
        assertThrows(IllegalArgumentException.class,
                () -> new TableRules(null, false, true));
    }

    /**
     * Коэффициент выплаты должен быть больше единицы.
     */
    @Test
    void invalidMultiplierTest() {
        assertThrows(IllegalArgumentException.class,
                () -> new TableRules(BigDecimal.ONE, false, true));

        assertThrows(IllegalArgumentException.class,
                () -> new TableRules(new BigDecimal("0.5"), false, true));
    }

    /**
     * Незначащие нули коэффициента удаляются.
     */
    @Test
    void normalizeTest() {
        assertEquals(rules,
                new TableRules(new BigDecimal("2.200"), true, false));
    }

    /**
     * Выплата за блэкджек зависит от правил стола.
     */
    @Test
    void blackjackTest() {
        assertEquals(money("22"),
                HandOutcome.BLACKJACK.payout(bet, rules));

        assertEquals(money("25"),
                HandOutcome.BLACKJACK.payout(bet));
    }

    /**
     * Коэффициент блэкджека не влияет на обычный выигрыш.
     */
    @Test
    void winTest() {
        assertEquals(money("20"),
                HandOutcome.WIN.payout(bet, rules));
    }

    /**
     * Правила при расчете выплаты не могут быть null.
     */
    @Test
    void nullRulesTest() {
        assertThrows(IllegalArgumentException.class,
                () -> HandOutcome.WIN.payout(bet, null));
    }

    private Money money(String value) {
        return new Money(new BigDecimal(value));
    }
}