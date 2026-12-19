package org.example.blackjack.bot;

import org.example.blackjack.model.Card;
import org.example.blackjack.model.HandEvaluator;
import org.example.blackjack.model.HandValue;
import org.example.blackjack.model.enums.ActionType;

import java.util.List;
import java.util.Set;

/**
 * Базовая стратегия многоколодного блэкджека.
 * Выбирает действие по таблицам жестких рук,
 * мягких рук и разделения пар.
 */
public class BasicStrategy implements PlayingStrategy {

    private final HandEvaluator evaluator = new HandEvaluator();

    private static final StrategyDecision H =
            StrategyDecision.HIT;

    private static final StrategyDecision S =
            StrategyDecision.STAND;

    private static final StrategyDecision D =
            StrategyDecision.DOUBLE_HIT;

    private static final StrategyDecision B =
            StrategyDecision.DOUBLE_STAND;

    private static final StrategyDecision R =
            StrategyDecision.SURRENDER_HIT;

    /**
     * Столбцы соответствуют картам дилера
     * от двойки до туза.
     * Строки соответствуют суммам от 8 до 17.
     */
    private static final StrategyDecision[][] HARD_TABLE = {
            // 2  3  4  5  6  7  8  9  10 A
            {H, H, H, H, H, H, H, H, H, H}, // 8
            {H, D, D, D, D, H, H, H, H, H}, // 9
            {D, D, D, D, D, D, D, D, H, H}, // 10
            {D, D, D, D, D, D, D, D, D, H}, // 11
            {H, H, S, S, S, H, H, H, H, H}, // 12
            {S, S, S, S, S, H, H, H, H, H}, // 13
            {S, S, S, S, S, H, H, H, H, H}, // 14
            {S, S, S, S, S, H, H, H, R, H}, // 15
            {S, S, S, S, S, H, H, R, R, R}, // 16
            {S, S, S, S, S, S, S, S, S, S}  // 17
    };

    /**
     * Таблица мягких рук.
     * Строки соответствуют суммам от 13 до 19.
     */
    private static final StrategyDecision[][] SOFT_TABLE = {
           //2  3  4  5  6  7  8  9  10 A
            {H, H, H, D, D, H, H, H, H, H}, // 13
            {H, H, H, D, D, H, H, H, H, H}, // 14
            {H, H, D, D, D, H, H, H, H, H}, // 15
            {H, H, D, D, D, H, H, H, H, H}, // 16
            {H, D, D, D, D, H, H, H, H, H}, // 17
            {S, B, B, B, B, S, S, H, H, H}, // 18
            {S, S, S, S, S, S, S, S, S, S}  // 19
    };

    private static final boolean P = true;
    private static final boolean N = false;

    /**
     * Таблица разделения пар.
     * P означает разделение, N означает переход
     * к обычной оценке руки.
     */
    private static final boolean[][] PAIR_TABLE = {
           //2  3  4  5  6  7  8  9  10 A
            {P, P, P, P, P, P, N, N, N, N}, // 2
            {P, P, P, P, P, P, N, N, N, N}, // 3
            {N, N, N, P, P, N, N, N, N, N}, // 4
            {N, N, N, N, N, N, N, N, N, N}, // 5
            {P, P, P, P, P, N, N, N, N, N}, // 6
            {P, P, P, P, P, P, N, N, N, N}, // 7
            {P, P, P, P, P, P, P, P, P, P}, // 8
            {P, P, P, P, P, N, P, P, N, N}, // 9
            {N, N, N, N, N, N, N, N, N, N}, // 10
            {P, P, P, P, P, P, P, P, P, P}  // Туз
    };

    /**
     * Создает базовую стратегию.
     */
    public BasicStrategy() {
    }

    /**
     * Выбирает действие по таблице базовой стратегии.
     *
     * @param context информация об игровой ситуации
     * @return выбранное доступное действие
     * @throws IllegalArgumentException если контекст null
     */
    @Override
    public ActionType chooseAction(BotContext context) {
        if (context == null) {
            throw new IllegalArgumentException("context must not be null");
        }

        List<Card> cards = context.hand().cards();

        Set<ActionType> available = context.availableActions();

        int dealerValue = context.dealerCard().rank().getValue();

        boolean hitSoft17 = context.rules().hitSoft17();

        HandValue value = evaluator.evaluateCards(cards);

        if (available.contains(ActionType.SPLIT)) {
            int pairValue = cards.getFirst().rank().getValue();

            if (pairValue == 8 && dealerValue == 11 && hitSoft17 && available.contains(ActionType.SURRENDER)) {
                return ActionType.SURRENDER;
            }

            if (shouldSplit(pairValue, dealerValue)) {
                return ActionType.SPLIT;
            }
        }

        StrategyDecision decision;

        if (value.soft()) {
            decision = softDecision(value.total(), dealerValue, hitSoft17);
        } else {
            decision = hardDecision(value.total(), dealerValue, hitSoft17);
        }

        return decision.resolve(available);
    }

    private boolean shouldSplit(int pairValue, int dealerValue) {
        return PAIR_TABLE[pairValue - 2][dealerValue - 2];
    }

    private StrategyDecision hardDecision(int total, int dealerValue, boolean hitSoft17) {

        if (total < 8) {
            return H;
        }

        if (total > 17) {
            return S;
        }

        if (hitSoft17 && dealerValue == 11) {
            if (total == 11) {
                return D;
            }

            if (total == 15) {
                return R;
            }

            if (total == 17) {
                return StrategyDecision.SURRENDER_STAND;
            }
        }

        return HARD_TABLE[total - 8][dealerValue - 2];
    }

    private StrategyDecision softDecision(
            int total, int dealerValue, boolean hitSoft17) {

        if (total < 13) {
            return H;
        }

        if (total > 19) {
            return S;
        }

        if (hitSoft17) {
            if (total == 18 && dealerValue == 2) {
                return B;
            }

            if (total == 19 && dealerValue == 6) {
                return B;
            }
        }

        return SOFT_TABLE[total - 13][dealerValue - 2];
    }
}