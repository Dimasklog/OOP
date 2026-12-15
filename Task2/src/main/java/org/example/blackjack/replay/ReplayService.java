package org.example.blackjack.replay;

import org.example.blackjack.model.*;
import org.example.blackjack.model.enums.*;
import org.example.blackjack.model.events.*;
import org.example.blackjack.model.snapshot.RoundSnapshot;

import java.util.List;

/**
 * Сервис воспроизведения раздачи по журналу событий.
 */
public class ReplayService {

    /**
     * Создает сервис воспроизведения раздачи.
     */
    public ReplayService() {
    }

    /**
     * Воспроизводит раздачу по начальному состоянию
     * и журналу событий.
     *
     * @param data данные для воспроизведения
     * @return воспроизведенная раздача
     * @throws IllegalArgumentException если данные null, начальное состояние некорректно или журнал содержит противоречия
     */
    public BlackjackRound replay(ReplayData data) {
        if (data == null) {
            throw new IllegalArgumentException("replay must not be null");
        }

        RoundSnapshot initial = data.initialState();

        List<Player> players = initial.players().stream()
                .map(playerSnapshot -> Player.fromSnapshot(playerSnapshot))
                .toList();

        Shoe shoe = Shoe.fromSnapshot(initial.shoe());

        BlackjackRound round = new BlackjackRound(
                players, shoe, initial.rules());

        if (!round.snapshot().equals(initial)) {
            throw new IllegalArgumentException("expected initial state before bets");
        }

        List<GameEvent> expected = data.events();
        int index = 0;

        while (index < expected.size()) {
            try {
                step(round, expected.get(index));
            } catch (IllegalStateException | IllegalArgumentException e) {
                throw new IllegalArgumentException("invalid event " + index, e);
            }

            List<GameEvent> actual = round.getEvents();
            int end = actual.size();

            if (end <= index || end > expected.size()|| !actual.subList(index, end).equals(expected.subList(index, end))) {
                throw new IllegalArgumentException("journal mismatch at " + index);
            }

            index = end;
        }

        return round;
    }

    private void step(BlackjackRound round, GameEvent event) {
        switch (round.getPhase()) {
            case BETTING -> {
                if (event instanceof BetPlacedEvent e) {
                    round.placeBet(e.playerId(), e.bet());
                } else {
                    round.start();
                }
            }

            case INSURANCE -> {
                if (!(event instanceof InsuranceDecisionEvent e)) {
                    throw new IllegalArgumentException(
                            "expected insurance decision");
                }

                if (e.decision().status() == InsuranceStatus.TAKEN) {
                    round.buyInsurance(
                            e.playerId(), e.decision().amount());
                } else {
                    round.declineInsurance(e.playerId());
                }
            }

            case PLAYER_TURNS -> {
                if (!(event instanceof PlayerActionEvent e)) {
                    throw new IllegalArgumentException(
                            "expected player action");
                }

                PlayerId id = e.playerId();
                int handIndex = e.handIndex();

                switch (e.actionType()) {
                    case HIT -> round.hit(id, handIndex);
                    case STAND -> round.stand(id, handIndex);
                    case SPLIT -> round.split(id, handIndex);
                    case DOUBLE -> round.doubleDown(id, handIndex);
                    case SURRENDER -> round.surrender(id, handIndex);
                }
            }

            case DEALER_TURN -> round.playDealer();

            case SETTLEMENT -> round.settle();

            case INITIAL_DEAL, FINISHED ->
                    throw new IllegalArgumentException(
                            "unexpected event");
        }
    }
}