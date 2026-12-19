package org.example;

import org.example.blackjack.bot.HiLoCounter;
import org.example.blackjack.model.Card;
import org.example.blackjack.model.enums.Rank;
import org.example.blackjack.model.enums.Suit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты счетчика Хай-Лоу.
 */
class HiLoCounterTests {

    private final HiLoCounter counter = new HiLoCounter(1);

    /**
     * Начальное состояние счетчика.
     */
    @Test
    void initialStateTest() {
        assertEquals(0, counter.getRunningCount());
        assertEquals(52, counter.getRemainingCards());
        assertEquals(0.0, counter.getTrueCount());
    }

    /**
     * Мелкие карты увеличивают счет.
     */
    @Test
    void lowCardsTest() {
        counter.observe(card(Rank.TWO));
        counter.observe(card(Rank.SIX));

        assertEquals(2, counter.getRunningCount());
        assertEquals(50, counter.getRemainingCards());
    }

    /**
     * Крупные карты уменьшают счет.
     */
    @Test
    void highCardsTest() {
        counter.observe(card(Rank.TEN));
        counter.observe(card(Rank.KING));
        counter.observe(card(Rank.ACE));

        assertEquals(-3, counter.getRunningCount());
    }

    /**
     * Нейтральные карты не изменяют счет.
     */
    @Test
    void neutralCardsTest() {
        counter.observe(card(Rank.SEVEN));
        counter.observe(card(Rank.EIGHT));
        counter.observe(card(Rank.NINE));

        assertEquals(0, counter.getRunningCount());
        assertEquals(49, counter.getRemainingCards());
    }

    /**
     * Проверка нормализованного счета.
     */
    @Test
    void trueCountTest() {
        counter.observe(card(Rank.TWO));
        counter.observe(card(Rank.THREE));

        assertEquals(2.08, counter.getTrueCount(), 0.0001);
    }

    /**
     * Сброс счетчика при замене башмака.
     */
    @Test
    void resetTest() {
        counter.observe(card(Rank.TWO));
        counter.reset(6);

        assertEquals(0, counter.getRunningCount());
        assertEquals(312, counter.getRemainingCards());
    }

    /**
     * После перебора всей колоды счет равен нулю.
     */
    @Test
    void fullDeckTest() {
        for (Rank rank : Rank.values()) {
            for (Suit suit : Suit.values()) {
                counter.observe(new Card(rank, suit));
            }
        }

        assertEquals(0, counter.getRunningCount());
        assertEquals(0, counter.getRemainingCards());
    }

    /**
     * Нельзя учитывать карты после исчерпания колоды.
     */
    @Test
    void emptyDeckTest() {
        for (Rank rank : Rank.values()) {
            for (Suit suit : Suit.values()) {
                counter.observe(new Card(rank, suit));
            }
        }

        assertThrows(IllegalStateException.class,
                () -> counter.observe(card(Rank.ACE)));

        assertThrows(IllegalStateException.class,
                () -> counter.getTrueCount());
    }

    /**
     * Количество колод должно быть положительным.
     */
    @Test
    void invalidDeckCountTest() {
        assertThrows(IllegalArgumentException.class,
                () -> new HiLoCounter(0));

        assertThrows(IllegalArgumentException.class,
                () -> new HiLoCounter(-1));
    }

    /**
     * Нельзя учитывать карту null.
     */
    @Test
    void nullCardTest() {
        assertThrows(IllegalArgumentException.class,
                () -> counter.observe(null));
    }

    private Card card(Rank rank) {
        return new Card(rank, Suit.SPADES);
    }
}