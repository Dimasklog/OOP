package org.example.blackjack.simulation;

import org.example.blackjack.model.enums.RoundPhase;
import org.example.blackjack.model.events.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Накопленная статистика симуляции блэкджека.
 */
public class SimulationResult {

    private long rounds;
    private long hands;
    private long wins;
    private long losses;
    private long pushes;
    private long blackjacks;
    private long surrenders;

    private BigDecimal initialBets = BigDecimal.ZERO;
    private BigDecimal totalBets = BigDecimal.ZERO;
    private BigDecimal totalPayouts = BigDecimal.ZERO;

    /**
     * Создает пустую статистику симуляции.
     */
    public SimulationResult() {
    }

    /**
     * Добавляет статистику одной завершенной раздачи.
     *
     * @param events журнал событий завершенной раздачи
     * @throws IllegalArgumentException если журнал null, пустой или раздача не завершена
     */
    public void addRound(List<GameEvent> events) {
        if (events == null || events.isEmpty()) {
            throw new IllegalArgumentException("events must not be null or empty");
        }

        if (!(events.getLast() instanceof PhaseChangedEvent end)
                || end.newPhase() != RoundPhase.FINISHED) {
            throw new IllegalArgumentException("round must be finished");
        }

        for (GameEvent event : events) {
            switch (event) {
                case BetPlacedEvent e -> {
                    initialBets = initialBets.add(e.bet().amount());
                }

                case HandSettledEvent e -> {
                    hands++;
                    totalBets = totalBets.add(e.bet().amount());
                    totalPayouts = totalPayouts.add(e.payout().amount());
                    switch (e.outcome()) {
                        case WIN -> wins++;
                        case LOSS -> losses++;
                        case PUSH -> pushes++;
                        case BLACKJACK -> blackjacks++;
                        case SURRENDER -> surrenders++;
                    }
                }

                case InsuranceSettledEvent e -> {
                    totalBets = totalBets.add(e.insuranceBet().amount());
                    totalPayouts = totalPayouts.add(e.payout().amount());
                }

                default -> {
                }
            }
        }
        rounds++;
    }

    /**
     * Добавляет результаты другой симуляции.
     *
     * @param other результаты другой симуляции
     * @throws IllegalArgumentException если результат null
     */
    public void merge(SimulationResult other) {
        if (other == null) {
            throw new IllegalArgumentException("result must not be null");
        }

        rounds += other.rounds;
        hands += other.hands;
        wins += other.wins;
        losses += other.losses;
        pushes += other.pushes;
        blackjacks += other.blackjacks;
        surrenders += other.surrenders;
        initialBets = initialBets.add(other.initialBets);
        totalBets = totalBets.add(other.totalBets);
        totalPayouts = totalPayouts.add(other.totalPayouts);
    }

    /**
     * Рассчитывает прибыль казино.
     *
     * @return разность всех ставок и выплат
     */
    public BigDecimal getCasinoProfit() {
        return totalBets.subtract(totalPayouts);
    }

    /**
     * Рассчитывает преимущество казино в процентах.
     *
     * @return преимущество казино
     * @throws IllegalStateException если первоначальные ставки отсутствуют
     */
    public BigDecimal getHouseEdge() {
        if (initialBets.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalStateException("initial bets must be positive");
        }

        BigDecimal casinoProfit = getCasinoProfit();

        return casinoProfit.multiply(BigDecimal.valueOf(100)).divide(initialBets, 6, RoundingMode.HALF_UP);
    }

    /**
     * Возвращает количество раздач.
     *
     * @return количество раздач
     */
    public long getRounds() {
        return rounds;
    }

    /**
     * Возвращает количество сыгранных рук.
     *
     * @return количество рук
     */
    public long getHands() {
        return hands;
    }

    /**
     * Возвращает количество обычных побед.
     *
     * @return количество побед
     */
    public long getWins() {
        return wins;
    }

    /**
     * Возвращает количество поражений.
     *
     * @return количество поражений
     */
    public long getLosses() {
        return losses;
    }

    /**
     * Возвращает количество ничьих.
     *
     * @return количество ничьих
     */
    public long getPushes() {
        return pushes;
    }

    /**
     * Возвращает количество побед с блэкджеком.
     *
     * @return количество побед с блэкджеком
     */
    public long getBlackjacks() {
        return blackjacks;
    }

    /**
     * Возвращает количество сдач.
     *
     * @return количество сдач
     */
    public long getSurrenders() {
        return surrenders;
    }

    /**
     * Возвращает сумму первоначальных ставок.
     *
     * @return сумма первоначальных ставок
     */
    public BigDecimal getInitialBets() {
        return initialBets;
    }

    /**
     * Возвращает сумму всех ставок.
     *
     * @return сумма всех ставок
     */
    public BigDecimal getTotalBets() {
        return totalBets;
    }

    /**
     * Возвращает сумму всех выплат.
     *
     * @return сумма всех выплат
     */
    public BigDecimal getTotalPayouts() {
        return totalPayouts;
    }
}