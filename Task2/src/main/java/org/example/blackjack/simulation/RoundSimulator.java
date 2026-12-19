package org.example.blackjack.simulation;

import org.example.blackjack.bot.*;
import org.example.blackjack.model.*;
import org.example.blackjack.model.actions.GameAction;
import org.example.blackjack.model.enums.RoundPhase;
import org.example.blackjack.model.view.HandView;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;

/**
 * Симулятор автоматических раздач блэкджека с одним ботом.
 * Сохраняет башмак и счетчик карт между раздачами.
 */
public class RoundSimulator {

    private static final PlayerId ID = new PlayerId(1);

    private final SimulationConfig config;
    private final Random random;
    private final BlackjackBot bot;
    private final HiLoCounter counter;
    private final Money balance;

    private Shoe shoe;

    /**
     * Создает симулятор с указанными настройками.
     *
     * @param config настройки симуляции
     * @throws IllegalArgumentException если настройки null
     */
    public RoundSimulator(SimulationConfig config) {
        if (config == null) {
            throw new IllegalArgumentException(
                    "config must not be null");
        }

        this.config = config;
        random = new Random(config.seed());

        counter = new HiLoCounter(config.deckCount());

        BettingStrategy betting = config.useHiLo() ? new HiLoBetStrategy(config.baseBet(), counter) : new FixedBetStrategy(config.baseBet());

        bot = new BlackjackBot(new BasicStrategy(), betting);

        balance = config.baseBet().multiply(BigDecimal.valueOf(40));
    }

    /**
     * Проводит одну автоматическую раздачу
     * и добавляет ее результат в статистику.
     *
     * @param result накопленная статистика
     * @throws IllegalArgumentException если результат null
     * @throws IllegalStateException если нарушена последовательность фаз или подсчета карт
     */
    public void simulate(SimulationResult result) {
        if (result == null) {
            throw new IllegalArgumentException("result must not be null");
        }

        Shoe prepared = Shoe.prepareForRound(shoe, BlackjackRound.requiredCardReserve(1), config.deckCount(), random);

        if (prepared != shoe) {
            shoe = prepared;
            counter.reset(shoe.getDeckCount());
        }

        Player player = new Player(ID, "Бот", balance);

        BlackjackRound round = new BlackjackRound(List.of(player), shoe, config.rules());

        round.placeBet(ID, bot.chooseBet(balance));
        round.start();

        while (round.getPhase() != RoundPhase.FINISHED) {
            switch (round.getPhase()) {
                case INSURANCE -> round.declineInsurance(ID);

                case PLAYER_TURNS -> playHand(round);

                case DEALER_TURN -> round.playDealer();

                case SETTLEMENT -> round.settle();

                default -> throw new IllegalStateException("unexpected phase");
            }
        }

        if (config.useHiLo()) {
            updateCounter(round);
        }

        result.addRound(round.getEvents());
    }

    private void playHand(BlackjackRound round) {
        int index = round.getCurrentHandIndex();

        HandView hand = round.getHandViews(ID).get(index);

        BotContext context = new BotContext(hand, round.getVisibleDealerCards().getFirst(), round.getAvailableActions(), round.getRules());

        GameAction action = bot.chooseAction(context, ID, index);

        action.execute(round);
    }

    private void updateCounter(BlackjackRound round) {
        for (HandView hand : round.getHandViews(ID)) {
            hand.cards().forEach(counter::observe);
        }

        round.getVisibleDealerCards().forEach(card -> counter.observe(card));

        if (counter.getRemainingCards() != shoe.remainingCards()) {
            throw new IllegalStateException("card count mismatch");
        }
    }
}