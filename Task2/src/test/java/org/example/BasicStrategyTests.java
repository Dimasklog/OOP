package org.example;

import org.example.blackjack.bot.BasicStrategy;
import org.example.blackjack.bot.BotContext;
import org.example.blackjack.model.*;
import org.example.blackjack.model.enums.*;
import org.example.blackjack.model.view.HandView;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BasicStrategyTests {

    private final BasicStrategy strategy = new BasicStrategy();

    private final Set<ActionType> basicActions =
            Set.of(ActionType.HIT, ActionType.STAND);

    private final Set<ActionType> doubleActions =
            Set.of(ActionType.HIT, ActionType.STAND,
                    ActionType.DOUBLE);

    private final Set<ActionType> splitActions =
            Set.of(ActionType.HIT, ActionType.STAND,
                    ActionType.DOUBLE, ActionType.SPLIT);

    /**
     * Контекст не может быть null.
     */
    @Test
    void nullContextTest() {
        assertThrows(IllegalArgumentException.class,
                () -> strategy.chooseAction(null));
    }

    /**
     * При восьми очках бот берет карту.
     */
    @Test
    void hitTest() {
        BotContext context = context(
                Rank.THREE, Rank.FIVE, Rank.TEN, basicActions);

        assertEquals(ActionType.HIT,
                strategy.chooseAction(context));
    }

    /**
     * При двадцати очках бот останавливается.
     */
    @Test
    void standTest() {
        BotContext context = context(
                Rank.KING, Rank.JACK, Rank.TEN, basicActions);

        assertEquals(ActionType.STAND,
                strategy.chooseAction(context));
    }

    /**
     * При одиннадцати очках против пятерки
     * бот удваивает ставку.
     */
    @Test
    void doubleTest() {
        BotContext context = context(
                Rank.FIVE, Rank.SIX, Rank.FIVE, doubleActions);

        assertEquals(ActionType.DOUBLE,
                strategy.chooseAction(context));
    }

    /**
     * При недоступном удвоении бот берет карту.
     */
    @Test
    void unavailableDoubleTest() {
        BotContext context = context(
                Rank.FIVE, Rank.SIX, Rank.FIVE, basicActions);

        assertEquals(ActionType.HIT,
                strategy.chooseAction(context));
    }

    /**
     * При мягких 18 и недоступном удвоении
     * бот останавливается против пятерки.
     */
    @Test
    void softDoubleFallbackTest() {
        BotContext context = context(
                Rank.ACE, Rank.SEVEN, Rank.FIVE, basicActions);

        assertEquals(ActionType.STAND,
                strategy.chooseAction(context));
    }

    /**
     * Бот разделяет пару восьмерок.
     */
    @Test
    void splitEightsTest() {
        BotContext context = context(
                Rank.EIGHT, Rank.EIGHT, Rank.TEN, splitActions);

        assertEquals(ActionType.SPLIT,
                strategy.chooseAction(context));
    }

    /**
     * Бот разделяет пару тузов.
     */
    @Test
    void splitAcesTest() {
        BotContext context = context(
                Rank.ACE, Rank.ACE, Rank.NINE, splitActions);

        assertEquals(ActionType.SPLIT,
                strategy.chooseAction(context));
    }

    /**
     * Бот не разделяет пару десяток.
     */
    @Test
    void noSplitTensTest() {
        BotContext context = context(
                Rank.TEN, Rank.TEN, Rank.SIX, splitActions);

        assertEquals(ActionType.STAND,
                strategy.chooseAction(context));
    }

    /**
     * При невозможности разделения
     * бот оценивает обычную сумму очков.
     */
    @Test
    void unavailableSplitTest() {
        BotContext context = context(
                Rank.EIGHT, Rank.EIGHT, Rank.TEN, basicActions);

        assertEquals(ActionType.HIT,
                strategy.chooseAction(context));
    }

    /**
     * При жестких 16 против десятки бот сдается.
     */
    @Test
    void surrenderTest() {
        BotContext context = context(
                Rank.TEN, Rank.SIX, Rank.TEN,
                Set.of(ActionType.HIT,
                        ActionType.STAND,
                        ActionType.SURRENDER));

        assertEquals(ActionType.SURRENDER,
                strategy.chooseAction(context));
    }

    /**
     * При запрещенной сдаче бот берет карту.
     */
    @Test
    void unavailableSurrenderTest() {
        BotContext context = context(
                Rank.TEN, Rank.SIX, Rank.TEN, basicActions);

        assertEquals(ActionType.HIT,
                strategy.chooseAction(context));
    }

    /**
     * Мягкие 17 отличаются от жестких 17.
     */
    @Test
    void softAndHardTest() {
        BotContext soft = context(
                Rank.ACE, Rank.SIX, Rank.FIVE, doubleActions);

        BotContext hard = context(
                Rank.TEN, Rank.SEVEN, Rank.FIVE, doubleActions);

        assertEquals(ActionType.DOUBLE,
                strategy.chooseAction(soft));

        assertEquals(ActionType.STAND,
                strategy.chooseAction(hard));
    }

    /**
     * Правило добора на мягких 17 влияет
     * на решение при 11 очках против туза.
     */
    @Test
    void hitSoft17RuleTest() {
        BotContext standard = context(
                Rank.FIVE, Rank.SIX, Rank.ACE, doubleActions);

        TableRules rules = new TableRules(
                new BigDecimal("2.5"), true, true);

        BotContext changed = new BotContext(
                standard.hand(),
                standard.dealerCard(),
                standard.availableActions(),
                rules);

        assertEquals(ActionType.HIT,
                strategy.chooseAction(standard));

        assertEquals(ActionType.DOUBLE,
                strategy.chooseAction(changed));
    }

    private BotContext context(Rank first,
                               Rank second,
                               Rank dealer,
                               Set<ActionType> actions) {

        RoundHand hand = new RoundHand(
                new Money(BigDecimal.TEN));

        hand.addCard(new Card(first, Suit.SPADES));
        hand.addCard(new Card(second, Suit.HEARTS));

        HandView view = hand.toView();

        return new BotContext(
                view,
                new Card(dealer, Suit.CLUBS),
                actions,
                TableRules.DEFAULT);
    }
}