package org.example.blackjack.replay;

import org.example.blackjack.model.events.GameEvent;
import org.example.blackjack.model.snapshot.RoundSnapshot;

import java.util.List;

/**
 * Данные для воспроизведения раздачи.
 *
 * @param initialState состояние раздачи до приема ставок
 * @param events журнал событий раздачи
 */
public record ReplayData(RoundSnapshot initialState,
                         List<GameEvent> events) {

    /**
     * Создает данные для воспроизведения раздачи.
     *
     * @param initialState начальное состояние раздачи
     * @param events журнал событий
     * @throws IllegalArgumentException если начальное состояние или журнал событий null
     * @throws NullPointerException если журнал содержит null
     */
    public ReplayData {
        if (initialState == null) {
            throw new IllegalArgumentException("initial state must not be null");
        }
        if (events == null) {
            throw new IllegalArgumentException("events must not be null");
        }

        events = List.copyOf(events);
    }
}