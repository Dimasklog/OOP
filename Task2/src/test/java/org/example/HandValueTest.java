package org.example;

import org.example.blackjack.model.*;
import org.example.blackjack.model.enums.Rank;
import org.example.blackjack.model.enums.Suit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты результата оценки руки.
 */
class HandValueTests {
    private final HandEvaluator evaluator = new HandEvaluator();
    private final Hand hand = new Hand();

    /**
     * Туз и шестерка дают мягкие 17 очков.
     */
    @Test
    void softTest() {
        add(Rank.ACE);
        add(Rank.SIX);

        assertEquals(new HandValue(17, true),
                evaluator.evaluateValue(hand));
    }

    /**
     * Десятка и семерка дают жесткие 17 очков.
     */
    @Test
    void hardTest() {
        add(Rank.TEN);
        add(Rank.SEVEN);

        assertEquals(new HandValue(17, false),
                evaluator.evaluateValue(hand));
    }

    /**
     * Из двух тузов один учитывается как 11 очков.
     */
    @Test
    void twoAcesTest() {
        add(Rank.ACE);
        hand.addCard(new Card(Rank.ACE, Suit.HEARTS));
        add(Rank.FIVE);

        assertEquals(new HandValue(17, true),
                evaluator.evaluateValue(hand));
    }

    /**
     * После добавления десятки мягкая рука
     * становится жесткой.
     */
    @Test
    void softToHardTest() {
        add(Rank.ACE);
        add(Rank.SIX);

        assertTrue(evaluator.evaluateValue(hand).soft());

        add(Rank.TEN);

        assertEquals(new HandValue(17, false),
                evaluator.evaluateValue(hand));
    }

    /**
     * Недопустимые значения результата оценки руки.
     */
    @Test
    void invalidValueTest() {
        assertThrows(IllegalArgumentException.class,
                () -> new HandValue(-1, false));

        assertThrows(IllegalArgumentException.class,
                () -> new HandValue(10, true));

        assertThrows(IllegalArgumentException.class,
                () -> new HandValue(22, true));
    }

    /**
     * Граничные значения мягкой руки и перебор.
     */
    @Test
    void limitsTest() {
        add(Rank.ACE);

        assertEquals(new HandValue(11, true),
                evaluator.evaluateValue(hand));

        add(Rank.KING);

        assertEquals(new HandValue(21, true),
                evaluator.evaluateValue(hand));

        add(Rank.QUEEN);
        add(Rank.TWO);

        assertEquals(new HandValue(23, false),
                evaluator.evaluateValue(hand));
    }

    private void add(Rank rank) {
        hand.addCard(new Card(rank, Suit.SPADES));
    }
}