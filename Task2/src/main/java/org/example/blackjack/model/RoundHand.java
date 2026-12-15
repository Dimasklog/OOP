package org.example.blackjack.model;

import org.example.blackjack.model.enums.HandStatus;
import org.example.blackjack.model.exceptions.IllegalMoveException;
import org.example.blackjack.model.snapshot.RoundHandSnapshot;
import org.example.blackjack.model.view.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Рука в раздаче со своей ставкой и состоянием.
 */
public class RoundHand {
    private final Hand hand = new Hand();
    private Money bet;
    private HandStatus status;
    private final HandEvaluator evaluator = new HandEvaluator();
    private final boolean fromSplit;

    /**
     * Создает пустую активную руку с указанной ставкой и происхождением.
     *
     * @param bet ставка руки
     * @param fromSplit true, если рука создана разделением пары
     * @throws IllegalArgumentException если ставка null или не больше нуля
     */
    public RoundHand(Money bet, boolean fromSplit){
        if (bet == null) {
            throw new IllegalArgumentException("bet must not be null");
        }
        if (bet.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("bet must be positive");
        }

        this.bet = bet;
        this.status = HandStatus.ACTIVE;
        this.fromSplit = fromSplit;
    }

    /**
     * Создает пустую активную руку с указанной ставкой.
     *
     * @param bet ставка руки
     * @throws IllegalArgumentException если ставка null или не больше нуля
     */
    public RoundHand(Money bet) {
        this(bet, false);
    }

    /**
     * Возвращает общую сумму очков руки.
     *
     * @return общая сумма очков
     */
    public int getTotal(){
        return evaluator.evaluate(hand);
    }

    /**
     * Добавляет карту в руку, при 21 останавливается, а при превышении 21 переходит в состояние перебора.
     *
     * @param card добавляемая карта
     * @throws IllegalArgumentException если {@code card == null}
     * @throws IllegalMoveException если {@code status.isFinished()}
     */
    public void addCard(Card card){
        if (card == null){
            throw new IllegalArgumentException("card must not be null");
        }
        if (status.isFinished()){
            throw new IllegalMoveException("status is finished, card must not be added");
        }
        hand.addCard(card);
        int newSum = getTotal();
        if (newSum > 21){
            status = HandStatus.BUST;
        } else if (newSum == 21) {
            status = HandStatus.STOOD;
        }
    }

    /**
     * Добровольная остановка.
     * @throws IllegalMoveException если {@code status.isFinished()} или {@code hand.getCards().size() < 2}
     */
    public void stand(){
        if (status.isFinished()){
            throw new IllegalMoveException("status must not be finished");
        }
        if (hand.getCards().size() < 2){
            throw new IllegalMoveException("initial distribution is not yet completed");
        }
        status = HandStatus.STOOD;
    }

    /**
     * Сдает активную руку из двух карт.
     * Возврат половины ставки выполняется при расчете раздачи.
     *
     * @throws IllegalMoveException если рука завершена, содержит не две карты или создана разделением
     */
    public void surrender() {
        if (status.isFinished()) {
            throw new IllegalMoveException("hand is already finished");
        }
        if (hand.getCards().size() != 2) {
            throw new IllegalMoveException("hand must have exactly two cards");
        }
        if (fromSplit){
            throw new IllegalMoveException("can not be from split");
        }

        status = HandStatus.SURRENDERED;
    }

    /**
     * Удваивает ставку, добавляет одну карту и завершает действия рукой.
     * При переборе рука сохраняет состояние BUST.
     *
     * @param card дополнительная карта
     * @throws IllegalArgumentException если карта null
     * @throws IllegalMoveException если рука завершена или содержит не две карты
     */
    public void doubleDown(Card card){
        if (card == null){
            throw new IllegalArgumentException("card must not be null");
        }
        if (status.isFinished()) {
            throw new IllegalMoveException("hand is already finished");
        }
        if (hand.getCards().size() != 2) {
            throw new IllegalMoveException("hand must have exactly two cards");
        }
        bet = bet.multiply(new BigDecimal("2"));
        addCard(card);
        if (getStatus() == HandStatus.ACTIVE){
            status = HandStatus.STOOD;
        }
    }

    /**
     * Проверяет наличие начального блэкджека.
     *
     * @return true, если исходная рука из двух карт дает 21 очко
     */
    public boolean isBlackjack(){
        if (!fromSplit && getCards().size() == 2 && getTotal() == 21){
            return true;
        }
        return false;
    }

    /**
     * Создает снимок текущего состояния руки.
     *
     * @return снимок руки
     */
    public RoundHandSnapshot snapshot() {
        return new RoundHandSnapshot(getCards(), bet, status, fromSplit);
    }

    /**
     * Восстанавливает руку из снимка состояния.
     *
     * @param snapshot снимок руки
     * @return восстановленная рука
     * @throws IllegalArgumentException если снимок null
     *                                  или состояние руки не соответствует картам
     */
    public static RoundHand fromSnapshot(RoundHandSnapshot snapshot) {
        if (snapshot == null) {
            throw new IllegalArgumentException("snapshot must not be null");
        }

        RoundHand roundHand = new RoundHand(
                snapshot.bet(), snapshot.fromSplit());

        for (Card card : snapshot.cards()) {
            if (roundHand.status.isFinished()) {
                throw new IllegalArgumentException(
                        "cards after finished hand");
            }
            roundHand.addCard(card);
        }

        roundHand.restoreStatus(snapshot.status());

        return roundHand;
    }

    /**
     * Возвращает неизменяемую копию списка карт.
     * Последующие изменения руки не меняют полученную копию.
     *
     * @return неизменяемая копия карт
     */
    public List<Card> getCards() {
        return hand.getCards();
    }

    /**
     * Возвращает ставку руки.
     *
     * @return ставка руки
     */
    public Money getBet() {
        return bet;
    }

    /**
     * Возвращает текущее состояние руки.
     *
     * @return состояние руки
     */
    public HandStatus getStatus() {
        return status;
    }

    /**
     * Проверяет происхождение руки.
     *
     * @return true, если рука создана разделением пары
     */
    public boolean isFromSplit(){
        return fromSplit;
    }

    /**
     * Создает неизменяемый снимок текущего состояния руки.
     *
     * @return снимок руки
     */
    public HandView toView(){
        return new HandView(getCards(), getBet(), getStatus(), getTotal());
    }

    private void restoreStatus(HandStatus savedStatus) {
        if (status == savedStatus) {
            return;
        }

        if (status == HandStatus.ACTIVE) {
            if (savedStatus == HandStatus.STOOD
                    && getCards().size() >= 2) {
                stand();
                return;
            }

            if (savedStatus == HandStatus.SURRENDERED
                    && getCards().size() == 2 && !fromSplit) {
                surrender();
                return;
            }
        }

        throw new IllegalArgumentException(
                "hand status does not match cards");
    }
}