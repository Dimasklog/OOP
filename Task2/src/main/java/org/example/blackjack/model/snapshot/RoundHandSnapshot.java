package org.example.blackjack.model.snapshot;

import org.example.blackjack.model.Card;
import org.example.blackjack.model.Money;
import org.example.blackjack.model.enums.HandStatus;

import java.math.BigDecimal;
import java.util.List;

/**
 * Снимок состояния руки в раздаче.
 *
 * @param cards карты руки
 * @param bet ставка руки
 * @param status текущее состояние руки
 * @param fromSplit получена ли рука после разделения
 */
public record RoundHandSnapshot(List<Card> cards, Money bet, HandStatus status, boolean fromSplit) {

    /**
     * Создает снимок состояния руки в раздаче.
     *
     * @param cards карты руки
     * @param bet ставка руки
     * @param status текущее состояние руки
     * @param fromSplit получена ли рука после разделения
     * @throws IllegalArgumentException если список карт, ставка или состояние null, либо ставка не больше нуля
     */
    public RoundHandSnapshot {
        if (cards == null) {
            throw new IllegalArgumentException("cards must not be null");
        }
        if (bet == null) {
            throw new IllegalArgumentException("bet must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (bet.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("bet must be positive");
        }

        cards = List.copyOf(cards);
    }
}