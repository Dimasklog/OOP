    package org.example.blackjack.model;

    import org.example.blackjack.model.enums.*;
    import org.example.blackjack.model.events.*;
    import org.example.blackjack.model.exceptions.*;
    import org.example.blackjack.model.snapshot.PlayerSnapshot;
    import org.example.blackjack.model.snapshot.RoundHandSnapshot;
    import org.example.blackjack.model.snapshot.RoundSnapshot;
    import org.example.blackjack.model.snapshot.ShoeSnapshot;
    import org.example.blackjack.model.view.*;

    import java.math.BigDecimal;
    import java.util.*;

    /**
     * Раздача блэкджека.
     * Хранит участников в порядке посадки, их руки,
     * башмак, руку дилера и текущую фазу раздачи.
     */
    public class BlackjackRound {
        private final TableRules rules;
        private final List<Player> players;
        private final Map<PlayerId, List<RoundHand>> hands = new LinkedHashMap<>();
        private final Shoe shoe;
        private final Hand dealerHand = new Hand();
        private RoundPhase phase = RoundPhase.BETTING;
        private final HandEvaluator evaluator = new HandEvaluator();
        private int currentPlayerIndex = -1;
        private int currentHandIndex = -1;
        private final Map<PlayerId, InsuranceDecision> insuranceDecisions = new LinkedHashMap<>();
        private final List<GameEvent> events = new ArrayList<>();
        private static final int MAX_HANDS_PER_PLAYER = 4;

        /**
         * Создает раздачу с указанными правилами стола
         * в фазе приема ставок.
         *
         * @param players участники в порядке посадки
         * @param shoe башмак для выдачи карт
         * @param rules правила игрового стола
         * @throws IllegalArgumentException если список игроков null или пустой, башмак или правила null, список содержит null или повторяющиеся идентификаторы
         */
        public BlackjackRound(List<Player> players, Shoe shoe, TableRules rules) {
            if (players == null) {
                throw new IllegalArgumentException("players must not be null");
            }
            if (players.isEmpty()) {
                throw new IllegalArgumentException("players must not be empty");
            }
            if (shoe == null) {
                throw new IllegalArgumentException("shoe must not be null");
            }
            if (rules == null){
                throw new IllegalArgumentException("rules must not be null");
            }

            for (Player player : players) {
                if (player == null) {
                    throw new IllegalArgumentException("player must not be null");
                }

                PlayerId id = player.getId();

                if (hands.containsKey(id)) {
                    throw new IllegalArgumentException("player ids must be unique");
                }

                hands.put(id, new ArrayList<>());
            }

            this.rules = rules;
            this.players = List.copyOf(players);
            this.shoe = shoe;
        }

        /**
         * Создает раздачу со стандартными правилами стола
         * в фазе приема ставок.
         *
         * @param players участники в порядке посадки
         * @param shoe башмак для выдачи карт
         * @throws IllegalArgumentException если список игроков null или пустой, башмак null, список содержит null или повторяющиеся идентификаторы
         */
        public BlackjackRound(List<Player> players, Shoe shoe){
            this(players, shoe, TableRules.DEFAULT);
        }

        /**
         * Принимает ставку игрока и создает его первую руку.
         *
         * @param playerId идентификатор игрока
         * @param bet ставка игрока
         * @throws IllegalArgumentException если идентификатор или ставка null, либо ставка не больше нуля
         * @throws IllegalMoveException если прием ставок завершен, игрок не участвует в раздаче или уже сделал ставку
         * @throws InsufficientFundsException если игроку не хватает денег
         */
        public void placeBet(PlayerId playerId, Money bet){
            if(playerId == null){
                throw new IllegalArgumentException("player id must not be null");
            }
            if (bet == null){
                throw new IllegalArgumentException("bet must not be null");
            }
            if (!phase.equals(RoundPhase.BETTING)){
                throw new IllegalMoveException("phase must be 'BETTING'");
            }
            Player player = findPlayer(playerId);

            List<RoundHand> playerHands = hands.get(playerId);

            if (!playerHands.isEmpty()) {
                throw new IllegalMoveException("bet has already been placed");
            }
            RoundHand roundHand = new RoundHand(bet);
            player.debit(bet);
            playerHands.add(roundHand);
            events.add(new BetPlacedEvent(playerId, bet));
        }

        /**
         * Начинает раздачу, выдает начальные карты и определяет следующую фазу.
         * @throws IllegalMoveException если раздача уже началась, не все участники сделали ставки или карт недостаточно
         */
        public void start(){
            validateInitialDeal();
            changePhase(RoundPhase.INITIAL_DEAL);
            dealInitialCards();
            choosePhaseAfterInitialDeal();
        }

        /**
         * Выдает карту текущей руке и обновляет очередь.
         *
         * @param playerId идентификатор игрока
         * @param handIndex индекс руки, начиная с нуля
         * @throws IllegalArgumentException если идентификатор null
         *                                  или индекс отрицательный
         * @throws IllegalMoveException если добор этой рукой сейчас запрещен
         * @throws ShoeEmptyException если в башмаке закончились карты
         */
        public void hit(PlayerId playerId, int handIndex){
            RoundHand currentHand = validateCurrentHand(playerId, handIndex);
            currentHand.addCard(shoe.draw());
            events.add(new PlayerActionEvent(playerId, handIndex, ActionType.HIT));
            advanceTurn();
        }

        /**
         * Останавливает текущую руку и обновляет очередь.
         *
         * @param playerId идентификатор игрока
         * @param handIndex индекс руки, начиная с нуля
         * @throws IllegalArgumentException если идентификатор null или индекс отрицательный
         * @throws IllegalMoveException если остановка этой рукой сейчас запрещена
         */
        public void stand(PlayerId playerId, int handIndex){
            RoundHand currentHand = validateCurrentHand(playerId, handIndex);
            currentHand.stand();
            events.add(new PlayerActionEvent(playerId, handIndex, ActionType.STAND));
            advanceTurn();
        }

        /**
         * Сдает текущую руку и обновляет очередь.
         *
         * @param playerId идентификатор игрока
         * @param handIndex индекс руки, начиная с нуля
         * @throws IllegalArgumentException если идентификатор null или индекс отрицательный
         * @throws IllegalMoveException если сдача этой рукой сейчас запрещена
         */
        public void surrender(PlayerId playerId, int handIndex){
            RoundHand currentHand = validateCurrentHand(playerId, handIndex);
            if (!rules.surrenderAllowed()){
                throw new IllegalMoveException("surrender not allowed");
            }
            currentHand.surrender();
            events.add(new PlayerActionEvent(playerId, handIndex, ActionType.SURRENDER));
            advanceTurn();
        }

        /**
         * Списывает дополнительную ставку, удваивает ставку руки
         * и выдает ей одну последнюю карту.
         *
         * @param playerId идентификатор игрока
         * @param handIndex индекс руки, начиная с нуля
         * @throws IllegalArgumentException если идентификатор null или индекс отрицательный
         * @throws IllegalMoveException если удвоение этой рукой сейчас запрещено
         * @throws InsufficientFundsException если не хватает денег
         * @throws ShoeEmptyException если башмак пуст
         */
        public void doubleDown(PlayerId playerId, int handIndex){
            RoundHand currentHand = validateCurrentHand(playerId, handIndex);
            if (currentHand.getCards().size() != 2){
                throw new IllegalMoveException("hand must have exactly two cards");
            }
            if (shoe.remainingCards() == 0){
                throw new ShoeEmptyException("shoe is empty");
            }
            Player currentPlayer = findPlayer(playerId);
            currentPlayer.debit(currentHand.getBet());
            currentHand.doubleDown(shoe.draw());
            events.add(new PlayerActionEvent(playerId, handIndex, ActionType.DOUBLE));
            advanceTurn();
        }

        /**
         * Разделяет текущую пару на две руки с одинаковыми ставками.
         * Списывает дополнительную ставку и выдает каждой руке по карте.
         * После разделения тузов обе руки останавливаются.
         *
         * @param playerId идентификатор игрока
         * @param handIndex индекс разделяемой руки
         * @throws IllegalArgumentException если идентификатор null или индекс отрицательный
         * @throws IllegalMoveException если разделение сейчас запрещено, достигнут лимит рук или недостаточно карт
         * @throws InsufficientFundsException если не хватает денег
         */
        public void split(PlayerId playerId, int handIndex){
            RoundHand currentHand = validateCurrentHand(playerId, handIndex);

            if (currentHand.getCards().size() != 2){
                throw new IllegalMoveException("hand must have exactly two cards");
            }
            if (currentHand.getCards().getFirst().rank() != currentHand.getCards().getLast().rank()){
                throw new IllegalMoveException("ranks must be same");
            }

            List<RoundHand> roundHandList = hands.get(playerId);

            if (roundHandList.size() >= MAX_HANDS_PER_PLAYER) {
                throw new IllegalMoveException("maximum of four hands per player");
            }
            if (shoe.remainingCards() < 2){
                throw new IllegalMoveException("not enough cards for split");
            }

            RoundHand roundHandFirst = new RoundHand(currentHand.getBet(), true);
            RoundHand roundHandSecond = new RoundHand(currentHand.getBet(), true);

            roundHandFirst.addCard(currentHand.getCards().getFirst());
            roundHandSecond.addCard(currentHand.getCards().getLast());

            findPlayer(playerId).debit(currentHand.getBet());

            roundHandFirst.addCard(shoe.draw());
            roundHandSecond.addCard(shoe.draw());

            if (currentHand.getCards().getFirst().rank() == Rank.ACE) {
                if (!roundHandFirst.getStatus().isFinished()) {
                    roundHandFirst.stand();
                }
                if (!roundHandSecond.getStatus().isFinished()) {
                    roundHandSecond.stand();
                }
            }

            roundHandList.set(handIndex, roundHandFirst);
            roundHandList.add(handIndex + 1, roundHandSecond);
            events.add(new PlayerActionEvent(playerId, handIndex, ActionType.SPLIT));
            advanceTurn();
        }

        /**
         * Принимает страховую ставку игрока.
         * Сумма не должна превышать половину основной ставки.
         *
         * @param playerId идентификатор игрока
         * @param amount сумма страховки
         * @throws IllegalArgumentException если данные null или сумма не положительная
         * @throws IllegalMoveException если решение сейчас запрещено или превышена максимальная сумма
         * @throws InsufficientFundsException если не хватает денег
         */
        public void buyInsurance(PlayerId playerId, Money amount){
            Player player = validateInsuranceDecision(playerId);
            InsuranceDecision decision = new InsuranceDecision(InsuranceStatus.TAKEN, amount);
            Money mainBet = hands.get(player.getId()).getFirst().getBet();
            Money maximum = mainBet.multiply(new BigDecimal("0.5"));
            if (amount.amount().compareTo(maximum.amount()) > 0){
                throw new IllegalMoveException("amount must not be bigger than maximum");
            }
            player.debit(amount);
            insuranceDecisions.put(playerId, decision);
            events.add(new InsuranceDecisionEvent(playerId, decision));
            completeInsuranceIfReady();
        }

        /**
         * Регистрирует отказ игрока от страховки.
         *
         * @param playerId идентификатор игрока
         * @throws IllegalArgumentException если идентификатор null
         * @throws IllegalMoveException если решение сейчас запрещено
         */
        public void declineInsurance(PlayerId playerId){
            validateInsuranceDecision(playerId);
            insuranceDecisions.put(playerId, new InsuranceDecision(InsuranceStatus.DECLINED, new Money(BigDecimal.ZERO)));
            events.add(new InsuranceDecisionEvent(playerId, insuranceDecisions.get(playerId)));
            completeInsuranceIfReady();
        }

        /**
         * Выполняет ход дилера согласно правилам стола.
         * Дилер берет карты до достижения 17 очков.
         * При мягких 17 решение зависит от правил стола.
         * Если нет рук для сравнения, дилер пропускает добор.
         *
         * @throws IllegalMoveException если текущая фаза не DEALER_TURN
         * @throws ShoeEmptyException если в башмаке закончились карты при необходимом доборе
         */
        public void playDealer(){
            if (phase != RoundPhase.DEALER_TURN){
                throw new IllegalMoveException("phase must be 'DEALER_TURN'");
            }
            if (hasHandsToCompare()){
                while (shouldDealerHit()){
                    dealerHand.addCard(shoe.draw());
                }
            }
            changePhase(RoundPhase.SETTLEMENT);
        }

        /**
         * Начисляет выплаты по всем рукам и завершает раздачу.
         * Нулевые выплаты пропускаются.
         *
         * @throws IllegalMoveException если сейчас не фаза расчетов или расчет уже выполнен
         */
        public void settle(){
            if (phase != RoundPhase.SETTLEMENT){
                throw new IllegalMoveException("phase must be 'SETTLEMENT'");
            }
            for (Player player: players){
                List<RoundHand> playerHands = hands.get(player.getId());

                for (int handIndex = 0; handIndex < playerHands.size(); handIndex++){
                    RoundHand roundHand = playerHands.get(handIndex);
                    HandOutcome outcome = determineOutcome(roundHand);
                    Money payout = outcome.payout(roundHand.getBet(), rules);
                    if (payout.amount().compareTo(BigDecimal.ZERO) > 0){
                        player.credit(payout);
                    }
                    events.add(new HandSettledEvent(player.getId(), handIndex, outcome, roundHand.getBet(), payout));
                }
            }
            changePhase(RoundPhase.FINISHED);
        }

        /**
         * Возвращает неизменяемые снимки рук игрока в порядке игры.
         *
         * @param playerId идентификатор игрока
         * @return неизменяемый список снимков рук
         * @throws IllegalArgumentException если идентификатор null
         * @throws IllegalMoveException если игрок не участвует в раздаче
         */
        public List<HandView> getHandViews(PlayerId playerId){
            if (playerId == null){
                throw new IllegalArgumentException("player id must not be null");
            }
            findPlayer(playerId);
            List<HandView> result = new ArrayList<>();
            for (RoundHand roundHand: hands.get(playerId)){
                result.add(roundHand.toView());
            }

            return List.copyOf(result);
        }

        /**
         * Возвращает неизменяемый снимок журнала событий.
         *
         * @return события в порядке возникновения
         */
        public List<GameEvent> getEvents(){
            return List.copyOf(events);
        }

        /**
         * Проверяет, разрешено ли показывать все карты дилера.
         *
         * @return true, если карты дилера раскрыты
         */
        public boolean isDealerRevealed(){
            return phase == RoundPhase.DEALER_TURN || phase == RoundPhase.SETTLEMENT || phase == RoundPhase.FINISHED;
        }

        /**
         * Рассчитывает консервативный запас карт на полную раздачу.
         * У каждого участника может быть до четырех рук по 21 карте,
         * у дилера — до 17 карт.
         *
         * @param playerCount количество участников
         * @return требуемый запас карт
         * @throws IllegalArgumentException если количество участников
         *                                  не положительное или слишком большое
         */
        public static int requiredCardReserve(int playerCount) {
            long reserve = (long) playerCount * MAX_HANDS_PER_PLAYER * 21 + 17;

            if (playerCount <= 0 || reserve > Integer.MAX_VALUE - 51) {
                throw new IllegalArgumentException("invalid player count");
            }

            return (int) reserve;
        }

        /**
         * Возвращает доступные действия текущей руки с учетом денег и карт.
         * Вне фазы действий игроков возвращает пустой набор.
         *
         * @return неизменяемый набор разрешенных действий
         */
        public Set<ActionType> getAvailableActions() {
            if (phase != RoundPhase.PLAYER_TURNS) {
                return Set.of();
            }

            Player player = players.get(currentPlayerIndex);
            List<RoundHand> playerHands = hands.get(player.getId());
            RoundHand hand = playerHands.get(currentHandIndex);

            EnumSet<ActionType> available = EnumSet.of(ActionType.STAND);

            if (shoe.remainingCards() > 0) {
                available.add(ActionType.HIT);
            }

            if (hand.getCards().size() == 2) {
                if (!hand.isFromSplit() && rules.surrenderAllowed()) {
                    available.add(ActionType.SURRENDER);
                }

                boolean funds = player.getBalance().amount().compareTo(hand.getBet().amount()) >= 0;

                if (funds && shoe.remainingCards() > 0) {
                    available.add(ActionType.DOUBLE);
                }

                if (funds
                        && shoe.remainingCards() >= 2
                        && playerHands.size() < MAX_HANDS_PER_PLAYER
                        && hand.getCards().getFirst().rank()
                        == hand.getCards().getLast().rank()) {
                    available.add(ActionType.SPLIT);
                }
            }

            return Set.copyOf(available);
        }

        /**
         * Создает снимок текущего состояния раздачи.
         *
         * @return снимок раздачи
         */
        public RoundSnapshot snapshot() {
            return new RoundSnapshot(rules, snapshotPlayers(), snapshotHands(), shoe.snapshot(),
                    dealerHand.getCards(), phase, currentPlayerIndex, currentHandIndex,
                    snapshotInsurance(), events);
        }

        /**
         * Восстанавливает раздачу из снимка состояния.
         *
         * @param snapshot снимок раздачи
         * @return восстановленная раздача
         * @throws IllegalArgumentException если снимок null
         *                                  или содержит некорректные данные
         */
        public static BlackjackRound fromSnapshot(RoundSnapshot snapshot) {
            if (snapshot == null) {
                throw new IllegalArgumentException("snapshot must not be null");
            }

            List<Player> players = snapshot.players().stream().map(
                    playerSnapshot -> Player.fromSnapshot(playerSnapshot)).toList();
            Shoe shoe = Shoe.fromSnapshot(snapshot.shoe());
            BlackjackRound round = new BlackjackRound(players, shoe, snapshot.rules());

            round.validateSnapshotIds(snapshot);

            round.restoreHands(snapshot.hands());
            round.restoreDealerHand(snapshot.dealerCards());
            round.restoreInsurance(snapshot.insuranceDecisions());

            round.phase = snapshot.phase();
            round.currentPlayerIndex = snapshot.currentPlayerIndex();
            round.currentHandIndex = snapshot.currentHandIndex();
            round.events.addAll(snapshot.events());

            round.validateRestoredState();

            return round;
        }
        /**
         * Возвращает видимые карты дилера.
         * До раскрытия доступна только первая карта.
         * До начальной раздачи список пуст.
         *
         * @return неизменяемый список видимых карт
         */
        public List<Card> getVisibleDealerCards(){
            List<Card> cards = dealerHand.getCards();
            if (cards.isEmpty()){
                return cards;
            } else if (isDealerRevealed()){
                return cards;
            } else {
                return List.of(cards.getFirst());
            }
        }


        /**
         * Возвращает полную сумму очков дилера, включая возможный перебор.
         *
         * @return сумма очков дилера
         * @throws IllegalMoveException если карты дилера еще не раскрыты
         */
        public int getDealerTotal(){
            if (!isDealerRevealed()){
                throw new IllegalMoveException("dealer must be revealed");
            }
            return evaluator.evaluate(dealerHand);
        }


        /**
         * Возвращает идентификатор игрока, который сейчас ходит.
         *
         * @return идентификатор текущего игрока
         * @throws IllegalMoveException если сейчас не фаза действий игроков
         */
        public PlayerId getCurrentPlayerId(){
            if (phase != RoundPhase.PLAYER_TURNS){
                throw new IllegalMoveException("phase must be 'PLAYER_TURNS'");
            }
            return players.get(currentPlayerIndex).getId();
        }

        /**
         * Возвращает индекс текущей руки игрока.
         * Индексация начинается с нуля.
         *
         * @return индекс текущей руки
         * @throws IllegalMoveException если сейчас не фаза действий игроков
         */
        public int getCurrentHandIndex(){
            if (phase != RoundPhase.PLAYER_TURNS){
                throw new IllegalMoveException("phase must be 'PLAYER_TURNS'");
            }
            return currentHandIndex;
        }


        /**
         * Возвращает текущую фазу раздачи.
         *
         * @return текущая фаза
         */
        public RoundPhase getPhase() {
            return phase;
        }

        /**
         * Возвращает неизменяемый список идентификаторов
         * игроков в порядке посадки.
         *
         * @return идентификаторы участников
         */
        public List<PlayerId> getPlayerIds() {
            return List.copyOf(hands.keySet());
        }

        /**
         * Возвращает правила игрового стола.
         *
         * @return правила стола
         */
        public TableRules getRules(){
            return rules;
        }

        private Player findPlayer(PlayerId playerId){
            for (Player player: players){
                if (player.getId().equals(playerId)){
                    return player;
                }
            }
            throw new IllegalMoveException("player did not find");
        }

        private void validateInitialDeal(){
            if (!phase.equals(RoundPhase.BETTING)){
                throw new IllegalMoveException("phase must be 'BETTING'");
            }
            for (Player player: players){
                if(hands.get(player.getId()).size() != 1){
                    throw new IllegalMoveException("each player must have exactly one hand");
                }
            }
            if (2 * (players.size() + 1) > shoe.remainingCards()){
                throw new IllegalMoveException("not enough cards for initial deal");
            }
        }

        private void dealInitialCards(){
            for (int i = 0; i < 2; i++) {
                for (Player player : players) {
                    RoundHand playerHand = hands.get(player.getId()).getFirst();
                    playerHand.addCard(shoe.draw());
                }
                dealerHand.addCard(shoe.draw());
            }
        }

        private boolean dealerHasBlackjack(){
            return dealerHand.getCards().size() == 2 && evaluator.evaluate(dealerHand) == 21;
        }

        private boolean selectFirstActiveHand(){
            currentPlayerIndex = -1;
            currentHandIndex = -1;
            for (int i = 0; i < players.size(); i++) {
                List<RoundHand> roundHands = hands.get(players.get(i).getId());
                for (int j = 0; j < roundHands.size(); j++) {
                    if (!roundHands.get(j).getStatus().isFinished()){
                        currentPlayerIndex = i;
                        currentHandIndex = j;
                        return true;
                    }
                }
            }
            return false;
        }

        private void choosePhaseAfterInitialDeal(){
            if (Rank.ACE == dealerHand.getCards().getFirst().rank()){
                beginInsurance();
            } else if (dealerHasBlackjack()) {
                changePhase(RoundPhase.SETTLEMENT);
            } else {
                if (selectFirstActiveHand()){
                    changePhase(RoundPhase.PLAYER_TURNS);
                } else {
                    changePhase(RoundPhase.SETTLEMENT);
                }
            }
        }

        private RoundHand validateCurrentHand(PlayerId playerId, int handIndex){
            if (playerId == null){
                throw new IllegalArgumentException("player id must not be null");
            }
            if (handIndex < 0){
                throw new IllegalArgumentException("hand index must be non-negative");
            }
            if (phase != RoundPhase.PLAYER_TURNS){
                throw new IllegalMoveException("phase must be 'PLAYER_TURNS'");
            }
            if (!playerId.equals(getCurrentPlayerId())){
                throw new IllegalMoveException("player id incorrect");
            }
            if (handIndex != getCurrentHandIndex()){
                throw new IllegalMoveException("hand index incorrect");
            }
            RoundHand currentHand = hands.get(playerId).get(handIndex);

            if (currentHand.getStatus().isFinished()) {
                throw new IllegalMoveException("hand is already finished");
            }

            return currentHand;
        }

        private void advanceTurn(){
            if (selectFirstActiveHand()){
                changePhase(RoundPhase.PLAYER_TURNS);
            } else {
                changePhase(RoundPhase.DEALER_TURN);
            }
        }
        private boolean hasHandsToCompare(){
            for (List<RoundHand> roundHandLists: hands.values()){
                for (RoundHand roundHand: roundHandLists){
                    if (roundHand.getStatus() == HandStatus.STOOD && !roundHand.isBlackjack()){
                        return true;
                    }
                }
            }
            return false;
        }

        private HandOutcome determineOutcome(RoundHand hand){
            if (hand.getStatus() == HandStatus.BUST){
                return HandOutcome.LOSS;
            } else if (dealerHasBlackjack()) {
                if (hand.isBlackjack()){
                    return HandOutcome.PUSH;
                } else {
                    return HandOutcome.LOSS;
                }
            } else if (hand.getStatus() == HandStatus.SURRENDERED) {
                return HandOutcome.SURRENDER;
            } else if (hand.isBlackjack()) {
                return HandOutcome.BLACKJACK;
            } else if (evaluator.evaluate(dealerHand) > 21) {
                return HandOutcome.WIN;
            } else {
                if (hand.getTotal() > evaluator.evaluate(dealerHand)){
                    return HandOutcome.WIN;
                } else if (hand.getTotal() < evaluator.evaluate(dealerHand)) {
                    return HandOutcome.LOSS;
                } else {
                    return HandOutcome.PUSH;
                }
            }
        }

        private void beginInsurance(){
            for (Player player: players){
                insuranceDecisions.put(player.getId(), new InsuranceDecision(InsuranceStatus.PENDING, new Money(BigDecimal.ZERO)));
            }
            changePhase(RoundPhase.INSURANCE);
        }

        private Player validateInsuranceDecision(PlayerId playerId){
            if (playerId == null){
                throw new IllegalArgumentException("player id must not be null");
            }
            if (phase != RoundPhase.INSURANCE){
                throw new IllegalMoveException("phase must be 'INSURANCE'");
            }
            Player player = findPlayer(playerId);
            InsuranceDecision decision = insuranceDecisions.get(playerId);
            if (decision.status().isDecided()){
                throw new IllegalMoveException("repeated decision is prohibited");
            }
            return player;
        }

        private void completeInsuranceIfReady(){
            for (InsuranceDecision decision: insuranceDecisions.values()){
                if (!decision.status().isDecided()){
                    return;
                }
            }
            if (dealerHasBlackjack()){
                for (Player player: players){
                    InsuranceDecision decision = insuranceDecisions.get(player.getId());
                    if (decision.status() == InsuranceStatus.TAKEN){
                        Money payout = decision.amount().multiply(new BigDecimal("3"));
                        player.credit(payout);
                        events.add(new InsuranceSettledEvent(player.getId(), decision.amount(), payout));
                    }
                }
                changePhase(RoundPhase.SETTLEMENT);
                return;
            }

            for (Player player : players) {
                InsuranceDecision decision =
                        insuranceDecisions.get(player.getId());

                if (decision.status() == InsuranceStatus.TAKEN) {
                    events.add(new InsuranceSettledEvent(
                            player.getId(),
                            decision.amount(),
                            new Money(BigDecimal.ZERO)));
                }
            }

            if (selectFirstActiveHand()) {
                changePhase(RoundPhase.PLAYER_TURNS);
            } else {
                changePhase(RoundPhase.SETTLEMENT);
            }
        }

        private void changePhase(RoundPhase newPhase){
            if (newPhase == null){
                throw new IllegalArgumentException("new phase must not be null");
            }
            if (phase == newPhase){return;}
            RoundPhase previousPhase = phase;
            phase = newPhase;
            events.add(new PhaseChangedEvent(previousPhase, newPhase));
        }

        private boolean shouldDealerHit(){
            HandValue value = evaluator.evaluateValue(dealerHand);
            return value.total() < 17 || (value.total() == 17 && value.soft() && rules.hitSoft17());
        }

        private List<PlayerSnapshot> snapshotPlayers() {
            return players.stream().map(player -> player.snapshot()).toList();
        }

        private Map<Long, List<RoundHandSnapshot>> snapshotHands() {
            Map<Long, List<RoundHandSnapshot>> result = new LinkedHashMap<>();
            for (Map.Entry<PlayerId, List<RoundHand>> entry : hands.entrySet()) {
                result.put(entry.getKey().value(), entry.getValue().stream().map(roundHand -> roundHand.snapshot()).toList());
            }
            return result;
        }

        private Map<Long, InsuranceDecision> snapshotInsurance() {
            Map<Long, InsuranceDecision> result = new LinkedHashMap<>();
            for (Map.Entry<PlayerId, InsuranceDecision> entry: insuranceDecisions.entrySet()){
                result.put(entry.getKey().value(), entry.getValue());
            }
            return result;
        }

        private void restoreHands(Map<Long, List<RoundHandSnapshot>> savedHands) {
            for (Map.Entry<Long, List<RoundHandSnapshot>> entry: savedHands.entrySet()){
                PlayerId id = new PlayerId(entry.getKey());
                List<RoundHand> restoredHands = entry.getValue().stream().map(roundHandSnapshot -> RoundHand.fromSnapshot(roundHandSnapshot)).toList();
                hands.get(id).addAll(restoredHands);

            }
        }

        private void restoreDealerHand(List<Card> cards) {
            for (Card c: cards){
                dealerHand.addCard(c);
            }
        }

        private void restoreInsurance(Map<Long, InsuranceDecision> decisions) {
            for(Map.Entry<Long, InsuranceDecision> entry: decisions.entrySet()){
                PlayerId id = new PlayerId(entry.getKey());
                insuranceDecisions.put(id, entry.getValue());
            }
        }

        private void validateSnapshotIds(RoundSnapshot snapshot) {
            Set<Long> playerIds = new HashSet<>();

            for (Player player : players) {
                playerIds.add(player.getId().value());
            }

            if (!playerIds.equals(snapshot.hands().keySet())) {
                throw new IllegalArgumentException(
                        "hand owners do not match players");
            }

            if (!playerIds.containsAll(snapshot.insuranceDecisions().keySet())) {
                throw new IllegalArgumentException(
                        "unknown player in insurance decisions");
            }
        }

        private void validateRestoredState() {
            validateRestoredHands();
            validateRestoredCards();
            validateRestoredDealer();
            validateRestoredTurn();
            validateRestoredInsurance();
        }
        private void validateRestoredHands() {

            for (List<RoundHand> playerHands : hands.values()) {
                if (playerHands.size() > MAX_HANDS_PER_PLAYER) {
                    throw new IllegalArgumentException("too many hands");
                }

                if (phase == RoundPhase.BETTING) {
                    if (playerHands.size() > 1) {
                        throw new IllegalArgumentException("too many hands during betting");
                    }
                } else if (playerHands.isEmpty()) {
                    throw new IllegalArgumentException("player must have at least one hand");
                }

                for (RoundHand hand : playerHands) {
                    if (phase == RoundPhase.BETTING && !hand.getCards().isEmpty()) {
                        throw new IllegalArgumentException("cards are not allowed during betting");
                    }

                    if (phase != RoundPhase.BETTING && hand.getCards().size() < 2) {
                        throw new IllegalArgumentException("hand must have at least two cards");
                    }

                    if ((phase == RoundPhase.DEALER_TURN  || phase == RoundPhase.SETTLEMENT  || phase == RoundPhase.FINISHED)  && !dealerHasBlackjack() && !hand.getStatus().isFinished()) {
                        throw new IllegalArgumentException("unfinished hand after player turns");
                    }

                    if (hand.getStatus() == HandStatus.SURRENDERED && !rules.surrenderAllowed()) {
                        throw new IllegalArgumentException("surrender is not allowed");
                    }

                    if (hand.isFromSplit() != (playerHands.size() > 1)) {
                        throw new IllegalArgumentException("invalid split state");
                    }
                }
            }
        }

        private void validateRestoredDealer() {
            int cardCount = dealerHand.getCards().size();

            if (phase == RoundPhase.INITIAL_DEAL) {
                throw new IllegalArgumentException(
                        "initial deal cannot be restored");
            }

            if (phase == RoundPhase.BETTING) {
                if (cardCount != 0) {
                    throw new IllegalArgumentException(
                            "dealer must have no cards during betting");
                }
                return;
            }

            if (cardCount < 2) {
                throw new IllegalArgumentException(
                        "dealer must have at least two cards");
            }

            if ((phase == RoundPhase.INSURANCE
                    || phase == RoundPhase.PLAYER_TURNS)
                    && cardCount != 2) {
                throw new IllegalArgumentException(
                        "dealer must have exactly two cards");
            }
        }

        private void validateRestoredTurn() {
            if (phase != RoundPhase.PLAYER_TURNS) {
                if (currentPlayerIndex != -1 || currentHandIndex != -1) {
                    throw new IllegalArgumentException(
                            "unexpected current player or hand");
                }
                return;
            }

            if (currentPlayerIndex < 0
                    || currentPlayerIndex >= players.size()) {
                throw new IllegalArgumentException(
                        "invalid current player index");
            }

            Player player = players.get(currentPlayerIndex);
            List<RoundHand> playerHands = hands.get(player.getId());

            if (currentHandIndex < 0
                    || currentHandIndex >= playerHands.size()) {
                throw new IllegalArgumentException(
                        "invalid current hand index");
            }

            if (playerHands.get(currentHandIndex).getStatus().isFinished()) {
                throw new IllegalArgumentException(
                        "current hand is already finished");
            }

            int savedPlayerIndex = currentPlayerIndex;
            int savedHandIndex = currentHandIndex;

            selectFirstActiveHand();

            if (currentPlayerIndex != savedPlayerIndex
                    || currentHandIndex != savedHandIndex) {
                throw new IllegalArgumentException(
                        "incorrect turn order");
            }
        }

        private void validateRestoredInsurance() {
            if (phase == RoundPhase.BETTING) {
                if (!insuranceDecisions.isEmpty()) {
                    throw new IllegalArgumentException(
                            "insurance during betting");
                }
                return;
            }

            boolean dealerShowsAce =
                    dealerHand.getCards().getFirst().rank() == Rank.ACE;

            if (!dealerShowsAce) {
                if (!insuranceDecisions.isEmpty()
                        || phase == RoundPhase.INSURANCE) {
                    throw new IllegalArgumentException(
                            "insurance requires dealer ace");
                }
                return;
            }

            if (!insuranceDecisions.keySet().equals(hands.keySet())) {
                throw new IllegalArgumentException(
                        "invalid insurance participants");
            }

            boolean hasPending = false;

            for (InsuranceDecision decision : insuranceDecisions.values()) {
                if (!decision.status().isDecided()) {
                    hasPending = true;
                }
            }

            if (hasPending != (phase == RoundPhase.INSURANCE)) {
                throw new IllegalArgumentException(
                        "insurance decisions do not match phase");
            }
        }

        private void validateRestoredCards() {
            List<Card> allCards = new ArrayList<>(
                    shoe.snapshot().cards());

            allCards.addAll(dealerHand.getCards());

            for (List<RoundHand> playerHands : hands.values()) {
                for (RoundHand hand : playerHands) {
                    allCards.addAll(hand.getCards());
                }
            }

            new ShoeSnapshot(allCards, shoe.getDeckCount());
        }
    }