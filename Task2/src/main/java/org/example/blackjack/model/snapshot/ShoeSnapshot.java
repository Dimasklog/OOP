package org.example.blackjack.model.snapshot;

import org.example.blackjack.model.Card;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Снимок состояния башмака.
 *
 * @param cards оставшиеся карты в текущем порядке
 * @param deckCount первоначальное количество колод
 */
public record ShoeSnapshot(List<Card> cards, int deckCount) {

    /**
     * Создает снимок состояния башмака.
     *
     * @param cards оставшиеся карты в текущем порядке
     * @param deckCount первоначальное количество колод
     * @throws IllegalArgumentException если список карт null,
     *                                  содержит null, количество колод
     *                                  не положительное или состав карт
     *                                  не соответствует количеству колод
     */
    public ShoeSnapshot {
        if (cards == null) {
            throw new IllegalArgumentException("cards must not be null");
        }
        if (deckCount <= 0) {
            throw new IllegalArgumentException("deck count must be positive");
        }
        if (cards.size() > deckCount * 52L) {
            throw new IllegalArgumentException("too many cards");
        }

        validateCards(cards, deckCount);
        cards = List.copyOf(cards);
    }

    private static void validateCards(List<Card> cards, int deckCount) {
        Map<Card, Integer> counts = new HashMap<>();

        for (Card card : cards) {
            if (card == null) {
                throw new IllegalArgumentException("card must not be null");
            }

            int count = counts.getOrDefault(card, 0) + 1;

            if (count > deckCount) {
                throw new IllegalArgumentException("too many copies of the same card");
            }

            counts.put(card, count);
        }
    }
}