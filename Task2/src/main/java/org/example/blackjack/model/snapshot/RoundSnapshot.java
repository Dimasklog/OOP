package org.example.blackjack.model.snapshot;

import org.example.blackjack.model.*;
import org.example.blackjack.model.enums.RoundPhase;
import org.example.blackjack.model.events.GameEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Снимок состояния раздачи блэкджека.
 *
 * @param rules правила игрового стола
 * @param players снимки игроков в порядке посадки
 * @param hands снимки рук игроков
 * @param shoe снимок башмака
 * @param dealerCards карты дилера
 * @param phase текущая фаза раздачи
 * @param currentPlayerIndex индекс текущего игрока
 * @param currentHandIndex индекс текущей руки
 * @param insuranceDecisions решения игроков по страховке
 * @param events журнал событий раздачи
 */
public record RoundSnapshot(
        TableRules rules,
        List<PlayerSnapshot> players,
        Map<Long, List<RoundHandSnapshot>> hands,
        ShoeSnapshot shoe,
        List<Card> dealerCards,
        RoundPhase phase,
        int currentPlayerIndex,
        int currentHandIndex,
        Map<Long, InsuranceDecision> insuranceDecisions,
        List<GameEvent> events
) {

    /**
     * Создает снимок состояния раздачи.
     *
     * @throws IllegalArgumentException если обязательные данные null, список игроков пустой или индексы меньше -1
     * @throws NullPointerException если коллекции содержат null
     */
    public RoundSnapshot {
        if (rules == null) {
            throw new IllegalArgumentException("rules must not be null");
        }
        if (players == null || players.isEmpty()) {
            throw new IllegalArgumentException("players must not be null or empty");
        }
        if (hands == null) {
            throw new IllegalArgumentException("hands must not be null");
        }
        if (shoe == null) {
            throw new IllegalArgumentException("shoe must not be null");
        }
        if (dealerCards == null) {
            throw new IllegalArgumentException("dealer cards must not be null");
        }
        if (phase == null) {
            throw new IllegalArgumentException("phase must not be null");
        }
        if (currentPlayerIndex < -1 || currentHandIndex < -1) {
            throw new IllegalArgumentException(
                    "indices must not be less than -1");
        }
        if (insuranceDecisions == null) {
            throw new IllegalArgumentException(
                    "insurance decisions must not be null");
        }
        if (events == null) {
            throw new IllegalArgumentException("events must not be null");
        }

        players = List.copyOf(players);
        hands = copyHands(hands);
        dealerCards = List.copyOf(dealerCards);
        insuranceDecisions = Map.copyOf(insuranceDecisions);
        events = List.copyOf(events);
    }

    private static Map<Long, List<RoundHandSnapshot>> copyHands(
            Map<Long, List<RoundHandSnapshot>> hands) {

        Map<Long, List<RoundHandSnapshot>> copy = new LinkedHashMap<>();

        for (Map.Entry<Long, List<RoundHandSnapshot>> entry
                : hands.entrySet()) {

            copy.put(entry.getKey(), List.copyOf(entry.getValue()));
        }

        return Map.copyOf(copy);
    }
}