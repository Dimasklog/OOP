package org.example.blackjack.bot;

import org.example.blackjack.model.Card;

/**
 * Счетчик карт по системе Хай-Лоу.
 */
public class HiLoCounter {

    private static final int CARDS_PER_DECK = 52;

    private int runningCount;
    private int remainingCards;

    /**
     * Создает счетчик для указанного количества колод.
     *
     * @param deckCount количество колод
     * @throws IllegalArgumentException если количество колод недопустимо
     */
    public HiLoCounter(int deckCount) {
        reset(deckCount);
    }

    /**
     * Учитывает очередную открытую карту.
     *
     * @param card открытая карта
     * @throws IllegalArgumentException если карта null
     * @throws IllegalStateException если все карты уже учтены
     */
    public void observe(Card card) {
        if (card == null) {
            throw new IllegalArgumentException("card must not be null");
        }
        if (remainingCards == 0) {
            throw new IllegalStateException("all cards have already been counted");
        }

        int value = card.rank().getValue();

        if (value >= 2 && value <= 6){
            runningCount++;
        } else if (value == 10 || value == 11){
            runningCount--;
        }

        remainingCards--;
    }

    /**
     * Сбрасывает счетчик при создании нового башмака.
     *
     * @param deckCount количество колод
     * @throws IllegalArgumentException если количество колод недопустимо
     */
    public void reset(int deckCount) {
        if (deckCount <= 0 || deckCount > Integer.MAX_VALUE / CARDS_PER_DECK) {
            throw new IllegalArgumentException("invalid deck count");
        }

        runningCount = 0;
        remainingCards = deckCount * CARDS_PER_DECK;
    }

    /**
     * Возвращает текущий счет Хай-Лоу.
     *
     * @return текущий счет
     */
    public int getRunningCount() {
        return runningCount;
    }

    /**
     * Возвращает нормализованный счет Хай-Лоу.
     *
     * @return нормализованный счет
     * @throws IllegalStateException если карт не осталось
     */
    public double getTrueCount() {
        if (remainingCards == 0) {
            throw new IllegalStateException("no remaining cards");
        }

        double remainingDecks = (double) remainingCards / CARDS_PER_DECK;

        return runningCount / remainingDecks;
    }

    /**
     * Возвращает количество оставшихся карт.
     *
     * @return количество оставшихся карт
     */
    public int getRemainingCards() {
        return remainingCards;
    }
}