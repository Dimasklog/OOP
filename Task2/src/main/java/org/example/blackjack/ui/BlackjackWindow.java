package org.example.blackjack.ui;

import org.example.blackjack.console.ConsoleText;
import org.example.blackjack.console.EventFormatter;
import org.example.blackjack.model.*;
import org.example.blackjack.model.actions.*;
import org.example.blackjack.model.enums.*;
import org.example.blackjack.model.events.*;
import org.example.blackjack.model.exceptions.*;
import org.example.blackjack.model.view.HandView;

import org.example.blackjack.bot.*;
import org.example.blackjack.model.snapshot.*;
import org.example.blackjack.persistence.GameSaveService;
import org.example.blackjack.replay.*;
import org.example.blackjack.ui.TableFile.Mode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Игровой стол Swing с изменяемым составом участников.
 * Все изменения интерфейса выполняются в потоке обработки событий Swing.
 *
 * @serial exclude
 */
public class BlackjackWindow extends JFrame {
    private static final Color FELT = new Color(28, 83, 62);
    private static final int MINIMUM_DECK_COUNT = 6;

    private Random random;
    private long seed;
    private final JTextField seedText = new JTextField(15);
    private final JButton save = new JButton("Сохранить");
    private final JButton load = new JButton("Открыть");
    private final JButton replay = new JButton("Повтор ↓");
    private final JButton settings = new JButton("Правила");
    private final JButton simulations = new JButton("Симуляции");
    private final JButton role = new JButton("Тип игрока");
    private SimulationWindow experiments;
    private TableRules rules = TableRules.DEFAULT;
    private RoundSnapshot initial;
    private final Map<PlayerId, Mode> modes = new LinkedHashMap<>();
    private final List<Integer> shuffles = new ArrayList<>();
    private final List<Card> seen = new ArrayList<>();
    private final HiLoCounter counter = new HiLoCounter(MINIMUM_DECK_COUNT);
    private final Timer botTimer = new Timer(550, e -> guarded(this::botStep));
    private boolean counted;
    private boolean restored;
    private boolean updating;
    private final JLabel ruleInfo = new JLabel();
    private final UiScale scaling;

    private JSplitPane bodySplit;
    private JSplitPane playSplit;
    private JScrollPane boardScroll;
    private JPanel actionButtons;

    private final List<Player> players = new ArrayList<>();
    private final Map<PlayerId, Money> bets = new LinkedHashMap<>();
    private final Map<HandKey, HandOutcome> results = new LinkedHashMap<>();

    private final DefaultTableModel rosterModel = new DefaultTableModel(
            new String[]{"Игрок", "Режим", "Баланс", "База"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable roster = new JTable(rosterModel);
    private final JPanel board = new JPanel() {
        @Override
        public Dimension getPreferredSize() {
            Dimension size = super.getPreferredSize();
            if (getParent() instanceof JViewport viewport && viewport.getWidth() > 0) {
                size.width = viewport.getWidth();
            }
            return size;
        }
    };
    private final JTextArea journal = new JTextArea();
    private final JLabel status = new JLabel();
    private final JLabel shoeInfo = new JLabel();

    private final JButton start = new JButton("Начать раздачу");

    private final JButton add = new JButton("+");
    private final JButton remove = new JButton("−");
    private final JButton changeBet = new JButton("Ставка");
    private final JButton topUp = new JButton("Баланс");

    private final JButton hit = new JButton("Взять карту");
    private final JButton stand = new JButton("Остановиться");
    private final JButton doubleDown = new JButton("Удвоить");
    private final JButton split = new JButton("Разделить");
    private final JButton surrender = new JButton("Сдаться");

    private final JPanel insurancePanel =
            new JPanel(new BorderLayout(6, 4));

    private final JLabel insurancePrompt = new JLabel();
    private final JTextField insuranceAmount = new JTextField(8);
    private final JButton buyInsurance = new JButton("Купить страховку");
    private final JButton declineInsurance = new JButton("Отказаться");

    private Shoe shoe;
    private BlackjackRound round;
    private List<Player> roundPlayers = List.of();
    private EventFormatter formatter;
    private PlayerId shownInsurancePlayer;

    private long nextId = 100;
    private int roundNumber;
    private int eventCursor;
    private int insuranceIndex;

    private record HandKey(PlayerId playerId, int handIndex) {
    }

    /**
     * Создает стол с двумя начальными участниками.
     *
     * @param seed зерно общего генератора случайных чисел
     */
    public BlackjackWindow(long seed) {
        super("Блэкджек");

        this.seed = seed;
        random = new Random(seed);
        botTimer.setRepeats(false);

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1050, 650));
        setSize(1240, 820);
        setLocationRelativeTo(null);

        scaling = new UiScale(this, this::applySizing);

        buildLayout(seed);
        bindActions();

        addPlayer("Вася", money("100", false), money("10", true));
        addPlayer("Петя", money("100", false), money("10", true));

        append("Зерно игры: " + seed);

        refresh();
        scaling.update();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                if (!isRoundActive()
                        || JOptionPane.showConfirmDialog(
                        BlackjackWindow.this,
                        "Раздача не завершена. Закрыть окно?",
                        "Выход",
                        JOptionPane.YES_NO_OPTION
                ) == JOptionPane.YES_OPTION) {
                    dispose();
                }
            }
        });
    }

    private void buildLayout(long seed) {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(
                BorderFactory.createEmptyBorder(12, 12, 12, 12)
        );
        setContentPane(root);

        JPanel heading = new JPanel(new BorderLayout(10, 4));

        seedText.setText("Зерно: " + seed);
        seedText.setToolTipText(seedText.getText());
        seedText.setEditable(false);
        JPanel tools = new JPanel(new GridLayout(1, 5, 6, 0));
        for (JButton button : List.of(save, load, replay, settings, simulations)) {
            tools.add(button);
        }
        replay.setToolTipText("Экспорт журнала текущей раздачи для повтора");
        heading.add(seedText, BorderLayout.WEST);
        heading.add(tools, BorderLayout.CENTER);
        heading.add(scaling.control(), BorderLayout.EAST);
        JPanel info = new JPanel(new BorderLayout(8, 2));
        info.add(status, BorderLayout.WEST);
        info.add(shoeInfo, BorderLayout.EAST);
        info.add(ruleInfo, BorderLayout.SOUTH);
        heading.add(info, BorderLayout.SOUTH);
        root.add(heading, BorderLayout.NORTH);
        start.setBackground(new Color(22, 97, 78));
        start.setForeground(Color.WHITE);
        simulations.setBackground(new Color(35, 65, 98));
        simulations.setForeground(Color.WHITE);
        roster.getTableHeader().setReorderingAllowed(false);
        roster.getColumnModel().getColumn(1).setPreferredWidth(120);
        roster.getColumnModel().getColumn(3).setPreferredWidth(54);
        roster.setSelectionBackground(new Color(190, 225, 213));
        roster.setShowVerticalLines(false);
        roster.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );
        roster.setRowHeight(26);

        JPanel rosterPanel = new JPanel(new BorderLayout(6, 6));
        rosterPanel.setBorder(
                BorderFactory.createTitledBorder("Участники стола")
        );
        rosterPanel.add(
                new JScrollPane(roster), BorderLayout.CENTER
        );

        JPanel management = new JPanel(new GridLayout(0, 2, 5, 5));
        add.setText("+ Игрок");
        remove.setText("Удалить");
        add.setToolTipText("Добавить игрока");
        remove.setToolTipText("Удалить выбранного игрока");
        changeBet.setToolTipText(
                "Изменить ставку выбранного игрока"
        );
        topUp.setToolTipText(
                "Пополнить баланс выбранного игрока"
        );

        for (JButton button : List.of(
                add, remove, changeBet, topUp, role)) {
            management.add(button);
        }

        JButton addBot = new JButton("+ Бот");
        addBot.addActionListener(e -> guarded(() -> addPlayerDialog(Mode.FIXED)));
        add.addPropertyChangeListener("enabled", e -> addBot.setEnabled(add.isEnabled()));
        management.add(addBot, 1);
        JPanel edits = new JPanel(new BorderLayout(4, 5));
        edits.add(management);
        edits.add(new JLabel("База — ставка до учета Хай-Лоу"), BorderLayout.NORTH);
        rosterPanel.add(edits, BorderLayout.SOUTH);

        board.setLayout(new BoxLayout(board, BoxLayout.Y_AXIS));
        board.setBackground(FELT);
        board.setBorder(
                BorderFactory.createEmptyBorder(12, 12, 12, 12)
        );

        journal.setEditable(false);
        journal.setLineWrap(true);
        journal.setWrapStyleWord(true);
        journal.setFont(
                new Font(Font.MONOSPACED, Font.PLAIN, 12)
        );

        JScrollPane journalScroll = new JScrollPane(journal);
        journalScroll.setBorder(
                BorderFactory.createTitledBorder("Журнал раздач")
        );

        boardScroll = new JScrollPane(board);
        boardScroll.getViewport().setBackground(FELT);
        boardScroll.getVerticalScrollBar().setUnitIncrement(24);

        playSplit = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                boardScroll,
                journalScroll
        );
        playSplit.setResizeWeight(0.76);

        bodySplit = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                rosterPanel,
                playSplit
        );
        bodySplit.setDividerLocation(360);

        root.add(bodySplit, BorderLayout.CENTER);

        JPanel controls = new JPanel(new BorderLayout(6, 6));

        insurancePanel.add(
                insurancePrompt, BorderLayout.NORTH
        );

        JPanel insuranceChoices = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );
        insuranceChoices.add(insuranceAmount);
        insuranceChoices.add(buyInsurance);
        insuranceChoices.add(declineInsurance);

        insurancePanel.add(
                insuranceChoices, BorderLayout.CENTER
        );

        controls.add(insurancePanel, BorderLayout.NORTH);

        actionButtons = new JPanel(
                new GridLayout(0, 5, 6, 6)
        );

        for (JButton button : List.of(
                hit, stand, doubleDown, split, surrender)) {
            actionButtons.add(button);
        }

        controls.add(actionButtons, BorderLayout.CENTER);
        controls.add(start, BorderLayout.SOUTH);

        root.add(controls, BorderLayout.SOUTH);
    }

    private void applySizing() {
        int width = getContentPane().getWidth() > 0
                ? getContentPane().getWidth()
                : getWidth();

        bodySplit.setDividerSize(scaling.px(8));
        bodySplit.setDividerLocation(
                Math.min(
                        scaling.px(360),
                        (int) (width * 0.38)
                )
        );

        playSplit.setDividerSize(scaling.px(8));

        if (playSplit.getHeight() > 0) {
            playSplit.setDividerLocation(0.76);
        }

        int columns = Math.max(
                1,
                Math.min(5, width / scaling.px(160))
        );

        ((GridLayout) actionButtons.getLayout())
                .setColumns(columns);

        roster.setRowHeight(scaling.px(28));
        roster.getTableHeader().setPreferredSize(
                new Dimension(0, scaling.px(32))
        );

        getContentPane().revalidate();
        validate();
        refresh();
    }

    /**
     * Освобождает окно и обработчики масштабирования.
     */
    @Override
    public void dispose() {
        botTimer.stop();
        if (experiments != null) experiments.dispose();
        if (scaling != null) {
            scaling.close();
        }

        super.dispose();
    }

    private void bindActions() {
        save.addActionListener(e -> fileDialog(false, false));
        load.addActionListener(e -> fileDialog(true, false));
        replay.addActionListener(e -> fileDialog(false, true));
        settings.addActionListener(e -> guarded(this::editRules));
        simulations.addActionListener(e -> {
            if (experiments == null) experiments = new SimulationWindow();
            experiments.setVisible(true);
            experiments.toFront();
        });
        role.addActionListener(e -> guarded(() -> {
            Player player = selectedPlayer();
            Mode mode = (Mode) JOptionPane.showInputDialog(this,
                    "Кто играет за " + player.getName() + "?", "Тип игрока",
                    JOptionPane.QUESTION_MESSAGE, null, Mode.values(), modes.get(player.getId()));
            if (mode != null) modes.put(player.getId(), mode);
        }));
        add.addActionListener(
                e -> guarded(() -> addPlayerDialog(Mode.HUMAN))
        );

        remove.addActionListener(e -> guarded(() -> {
            Player player = selectedPlayer();

            players.remove(player);
            bets.remove(player.getId());
            modes.remove(player.getId());

            append(player.getName() + " покинул стол.");
        }));

        changeBet.addActionListener(e -> guarded(() -> {
            Player player = selectedPlayer();

            String input = JOptionPane.showInputDialog(
                    this,
                    "Новая ставка: " + player.getName(),
                    bets.get(player.getId()).amount().toPlainString()
            );

            if (input != null) {
                bets.put(player.getId(), money(input, true));
            }
        }));

        topUp.addActionListener(e -> guarded(() -> {
            Player player = selectedPlayer();

            String input = JOptionPane.showInputDialog(
                    this,
                    "Сумма пополнения: " + player.getName(),
                    "100"
            );

            if (input != null) {
                Money amount = money(input, true);
                player.credit(amount);

                append(
                        player.getName()
                                + ": пополнение "
                                + amount.amount().toPlainString()
                );
            }
        }));

        start.addActionListener(
                e -> guarded(this::beginRound)
        );

        hit.addActionListener(
                e -> guarded(() -> perform(ActionType.HIT))
        );
        stand.addActionListener(
                e -> guarded(() -> perform(ActionType.STAND))
        );
        doubleDown.addActionListener(
                e -> guarded(() -> perform(ActionType.DOUBLE))
        );
        split.addActionListener(
                e -> guarded(() -> perform(ActionType.SPLIT))
        );
        surrender.addActionListener(
                e -> guarded(() -> perform(ActionType.SURRENDER))
        );

        buyInsurance.addActionListener(e -> guarded(() -> {
            round.buyInsurance(
                    roundPlayers.get(insuranceIndex).getId(),
                    money(insuranceAmount.getText(), true)
            );
            selectInsurancePlayer();
        }));

        declineInsurance.addActionListener(e -> guarded(() -> {
            round.declineInsurance(
                    roundPlayers.get(insuranceIndex).getId()
            );
            selectInsurancePlayer();
        }));

        roster.getSelectionModel().addListSelectionListener(e -> {
            if (!updating && !e.getValueIsAdjusting()) {
                updateControls();
            }
        });
    }

    private void addPlayerDialog(Mode defaultMode) {
        JTextField name = new JTextField(
                "Игрок " + (players.size() + 1)
        );
        JTextField balance = new JTextField("100");
        JTextField bet = new JTextField("10");

        JComboBox<Mode> mode = new JComboBox<>(Mode.values());
        mode.setSelectedItem(defaultMode);
        JPanel form = new JPanel(new GridLayout(4, 2, 8, 8));
        form.add(new JLabel("Тип игрока:"));
        form.add(mode);

        form.add(new JLabel("Имя:"));
        form.add(name);

        form.add(new JLabel("Начальный баланс:"));
        form.add(balance);

        form.add(new JLabel("Ставка:"));
        form.add(bet);

        int answer = JOptionPane.showConfirmDialog(
                this,
                form,
                "Новый игрок",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (answer == JOptionPane.OK_OPTION) {
            String value = name.getText().trim();

            if (value.isEmpty()) {
                throw new IllegalArgumentException(
                        "Введите имя игрока."
                );
            }

            addPlayer(
                    value,
                    money(balance.getText(), false),
                    money(bet.getText(), true)
            );

            modes.put(players.getLast().getId(), (Mode) mode.getSelectedItem());
            append(value + " присоединился к столу.");
        }
    }

    private void addPlayer(String name, Money balance, Money bet) {
        while (nextId <= 0 || bets.containsKey(new PlayerId(nextId))) {
            nextId = nextId <= 0 ? 100 : nextId + 100;
        }
        Player player = new Player(
                new PlayerId(nextId),
                name,
                balance
        );

        nextId += 100;

        players.add(player);
        modes.put(player.getId(), Mode.HUMAN);
        bets.put(player.getId(), bet);
    }

    private Player selectedPlayer() {
        int index = roster.getSelectedRow();

        if (index < 0 || index >= players.size()) {
            throw new IllegalArgumentException(
                    "Выберите игрока в таблице."
            );
        }

        return players.get(index);
    }

    private void beginRound() {
        List<Player> participants = new ArrayList<>();

        for (Player player : players) {
            if (player.getBalance().amount()
                    .compareTo(bets.get(player.getId()).amount()) >= 0) {
                participants.add(player);
            } else {
                append(
                        player.getName()
                                + " пропускает раздачу: недостаточно денег."
                );
            }
        }

        if (participants.isEmpty()) {
            throw new IllegalArgumentException(
                    "Некому сделать ставку. Пополните баланс."
            );
        }

        int reserve = BlackjackRound.requiredCardReserve(
                participants.size()
        );

        Shoe prepared = Shoe.prepareForRound(
                shoe,
                reserve,
                MINIMUM_DECK_COUNT,
                random
        );

        if (prepared != shoe) {
            shuffles.add(prepared.getDeckCount());
            counter.reset(prepared.getDeckCount());
            seen.clear();
            append(
                    "Подготовлен башмак: "
                            + prepared.getDeckCount()
                            + " колод."
            );
        }

        shoe = prepared;
        roundPlayers = List.copyOf(participants);
        round = new BlackjackRound(roundPlayers, shoe, rules);
        initial = round.snapshot();
        restored = false;
        counted = false;
        resetLog();
        append("\n=== Раздача " + (++roundNumber) + " ===");
        for (Player player : roundPlayers) {
            PlayerId id = player.getId();
            Money bet = modes.get(id) == Mode.HUMAN ? bets.get(id) : bot(id).chooseBet(player.getBalance());
            round.placeBet(id, bet);
        }
        round.start();
        selectInsurancePlayer();
    }

    private void resetLog() {

        Map<PlayerId, String> names = new LinkedHashMap<>();

        for (Player player : roundPlayers) {
            names.put(player.getId(), player.getName());
        }

        formatter = new EventFormatter(names);
        eventCursor = 0;
        insuranceIndex = 0;
        shownInsurancePlayer = null;
        results.clear();

    }

    private void perform(ActionType type) {
        PlayerId id = round.getCurrentPlayerId();
        int index = round.getCurrentHandIndex();

        GameAction action = switch (type) {
            case HIT -> new HitAction(id, index);
            case STAND -> new StandAction(id, index);
            case DOUBLE -> new DoubleAction(id, index);
            case SPLIT -> new SplitAction(id, index);
            case SURRENDER -> new SurrenderAction(id, index);
        };

        action.execute(round);
    }

    private void guarded(Runnable operation) {
        try {
            operation.run();
            publishEvents();

            if (round != null) {
                while (round.getPhase() == RoundPhase.DEALER_TURN
                        || round.getPhase() == RoundPhase.SETTLEMENT) {

                    if (round.getPhase() == RoundPhase.DEALER_TURN) {
                        round.playDealer();
                    } else {
                        round.settle();
                    }

                    publishEvents();
                }
            }
        } catch (InsufficientFundsException e) {
            error("Недостаточно денег для этого действия.");
        } catch (IllegalMoveException e) {
            error("Это действие сейчас запрещено правилами.");
        } catch (ShoeEmptyException e) {
            error(
                    "В башмаке закончились карты. "
                            + "Раздача не завершена."
            );
        } catch (IllegalArgumentException e) {
            error(e.getMessage());
        }

        refresh();
        scheduleBot();
    }

    private void publishEvents() {
        if (round == null) {
            return;
        }

        if (restored && !counted) syncRestoredRound();
        if (!counted && round.getPhase() == RoundPhase.FINISHED) {
            for (PlayerId id : round.getPlayerIds()) {
                for (HandView hand : round.getHandViews(id)) {
                    hand.cards().forEach(this::observe);
                }
            }
            round.getVisibleDealerCards().forEach(this::observe);
            counted = true;
            // Отделяем итог раздачи от последующих пополнений баланса.
            round = BlackjackRound.fromSnapshot(round.snapshot());
            restored = false;
        }
        List<GameEvent> events = round.getEvents();

        while (eventCursor < events.size()) {
            GameEvent event = events.get(eventCursor++);
            append(formatter.format(event));

            if (event instanceof HandSettledEvent settled) {
                results.put(
                        new HandKey(
                                settled.playerId(),
                                settled.handIndex()
                        ),
                        settled.outcome()
                );
            }
        }
    }

    private void refresh() {
        updating = true;
        int selected = roster.getSelectedRow();
        rosterModel.setRowCount(0);

        for (Player player : players) {
            rosterModel.addRow(new Object[]{
                    player.getName(),
                    modes.get(player.getId()),
                    player.getBalance().amount().toPlainString(),
                    bets.get(player.getId()).amount().toPlainString()
            });
        }

        if (!players.isEmpty()) {
            int index = Math.max(
                    0,
                    Math.min(selected, players.size() - 1)
            );

            if (round != null
                    && round.getPhase() == RoundPhase.PLAYER_TURNS) {

                for (int i = 0; i < players.size(); i++) {
                    if (players.get(i).getId()
                            .equals(round.getCurrentPlayerId())) {
                        index = i;
                    }
                }
            }

            roster.setRowSelectionInterval(index, index);
        }

        updating = false;
        board.removeAll();
        JPanel activeSection = null;

        if (round == null) {
            board.add(welcome());
        } else {
            String dealer = round.isDealerRevealed()
                    ? "Дилер — очки: " + round.getDealerTotal()
                    : "Дилер — вторая карта закрыта";

            board.add(cardSection(
                    dealer,
                    round.getVisibleDealerCards(),
                    !round.isDealerRevealed()
            ));

            for (Player player : roundPlayers) {
                List<HandView> hands = round.getHandViews(
                        player.getId()
                );

                for (int i = 0; i < hands.size(); i++) {
                    HandView hand = hands.get(i);

                    boolean current =
                            round.getPhase() == RoundPhase.PLAYER_TURNS
                                    && player.getId()
                                    .equals(round.getCurrentPlayerId())
                                    && i == round.getCurrentHandIndex();

                    HandOutcome outcome = results.get(
                            new HandKey(player.getId(), i)
                    );

                    String title = (current ? "▶ " : "")
                            + player.getName()
                            + " (ID: " + player.getId().value() + ")"
                            + ", рука " + (i + 1)
                            + " — " + hand.total() + " очков"
                            + ", ставка "
                            + hand.bet().amount().toPlainString()
                            + ", "
                            + (outcome == null
                            ? ConsoleText.status(hand.status())
                            : ConsoleText.outcome(outcome));

                    JPanel section = cardSection(
                            title,
                            hand.cards(),
                            false
                    );

                    board.add(section);

                    if (current) {
                        activeSection = section;
                    }
                }
            }
        }

        scaling.apply(getContentPane());

        board.revalidate();
        board.repaint();

        if (activeSection != null) {
            JPanel visible = activeSection;

            SwingUtilities.invokeLater(() -> {
                if (visible.getParent() == board) {
                    Rectangle target = visible.getBounds();
                    Dimension extent =
                            boardScroll.getViewport().getExtentSize();

                    target.width = Math.min(
                            target.width, extent.width
                    );
                    target.height = Math.min(
                            target.height, extent.height
                    );

                    board.scrollRectToVisible(target);
                }
            });
        }

        String count = counter.getRemainingCards() == 0 ? "—"
                : String.format("%+.2f", counter.getTrueCount());
        shoeInfo.setText(shoe == null ? "Башмак подготовится перед раздачей"
                : "Карт в башмаке: " + shoe.remainingCards()
                + "     Хай-Лоу до следующей ставки: " + count);
        String payout = rules.blackjackMultiplier().compareTo(new BigDecimal("2.5")) == 0
                ? "3:2" : rules.blackjackMultiplier().compareTo(new BigDecimal("2.2")) == 0
                ? "6:5" : "×" + rules.blackjackMultiplier().toPlainString();
        ruleInfo.setText("Блэкджек " + payout + "     •     Мягкие 17 — "
                + (rules.hitSoft17() ? "добор" : "стоп") + "     •     Сдача "
                + (rules.surrenderAllowed() ? "разрешена" : "запрещена"));
        updateControls();
    }

    private void updateControls() {
        boolean active = isRoundActive();
        boolean selected = roster.getSelectedRow() >= 0;

        settings.setEnabled(!active);
        role.setEnabled(!active && selected);
        save.setEnabled(round != null);
        replay.setEnabled(initial != null);
        add.setEnabled(!active);
        remove.setEnabled(!active && selected);
        changeBet.setEnabled(!active && selected);
        topUp.setEnabled(!active && selected);

        boolean canBet = false;

        for (Player player : players) {
            if (player.getBalance().amount()
                    .compareTo(bets.get(player.getId()).amount()) >= 0) {
                canBet = true;
            }
        }

        start.setEnabled(!active && canBet);
        start.setText(
                round == null
                        ? "Начать раздачу"
                        : "Следующая раздача"
        );

        boolean turn = round != null
                && round.getPhase() == RoundPhase.PLAYER_TURNS;

        Set<ActionType> available = round == null || botTurn()
                ? Set.of()
                : round.getAvailableActions();

        hit.setEnabled(available.contains(ActionType.HIT));
        stand.setEnabled(available.contains(ActionType.STAND));
        doubleDown.setEnabled(available.contains(ActionType.DOUBLE));
        split.setEnabled(available.contains(ActionType.SPLIT));
        surrender.setEnabled(available.contains(ActionType.SURRENDER));

        if (turn) {
            PlayerId id = round.getCurrentPlayerId();
            Player player = roundPlayers.get(0);

            for (Player candidate : roundPlayers) {
                if (candidate.getId().equals(id)) {
                    player = candidate;
                }
            }

            status.setText(
                    "Ходит " + player.getName()
                            + ", рука "
                            + (round.getCurrentHandIndex() + 1)
            );
        } else {
            status.setText(
                    round == null
                            ? "Подготовка стола"
                            : ConsoleText.phase(round.getPhase())
            );
        }

        boolean insurance = round != null
                && round.getPhase() == RoundPhase.INSURANCE;

        insurancePanel.setVisible(insurance && !botTurn());

        if (insurance && !botTurn()) {
            Player player = roundPlayers.get(insuranceIndex);

            Money maximum = round.getHandViews(player.getId())
                    .getFirst().bet()
                    .multiply(new BigDecimal("0.5"));

            insurancePrompt.setText(
                    player.getName()
                            + ": страховка до "
                            + maximum.amount().toPlainString()
            );

            if (!player.getId().equals(shownInsurancePlayer)) {
                insuranceAmount.setText(
                        maximum.amount().toPlainString()
                );
                shownInsurancePlayer = player.getId();
            }

            buyInsurance.setEnabled(
                    player.getBalance().amount().signum() > 0
            );
        }
    }

    private JPanel welcome() {
        JPanel pane = new JPanel(new GridBagLayout());
        pane.setOpaque(false);
        pane.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel box = new JPanel(new GridLayout(0, 1, 0, 8));
        box.setOpaque(false);
        JLabel title = new JLabel("Блэкджек", SwingConstants.CENTER);
        title.setFont(new Font(Font.SERIF, Font.BOLD, 39));
        title.setForeground(new Color(252, 226, 168));
        box.add(title);
        for (String line : List.of("Добавьте бота или играйте вдвоем.",
                "Для старта нажмите «Начать раздачу».")) {
            JLabel text = new JLabel(line, SwingConstants.CENTER);
            text.setForeground(Color.WHITE);
            box.add(text);
        }
        pane.add(box);
        return pane;
    }

    private void editRules() {
        JComboBox<String> payout = new JComboBox<>(new String[]{"3:2", "6:5"});
        payout.setSelectedIndex(rules.blackjackMultiplier().compareTo(new BigDecimal("2.2")) == 0 ? 1 : 0);
        JCheckBox soft = new JCheckBox("Дилер добирает на мягких 17", rules.hitSoft17());
        JCheckBox surrenderRule = new JCheckBox("Разрешить сдачу", rules.surrenderAllowed());
        Object[] fields = {"Выплата за блэкджек", payout, soft, surrenderRule};
        if (JOptionPane.showConfirmDialog(this, fields, "Правила следующей раздачи",
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            rules = new TableRules(new BigDecimal(payout.getSelectedIndex() == 0 ? "2.5" : "2.2"),
                    soft.isSelected(), surrenderRule.isSelected());
        }
    }

    private BlackjackBot bot(PlayerId id) {
        BettingStrategy strategy = modes.get(id) == Mode.HILO
                ? new HiLoBetStrategy(bets.get(id), counter) : new FixedBetStrategy(bets.get(id));
        return new BlackjackBot(new BasicStrategy(), strategy);
    }

    private boolean botTurn() {
        if (round == null) return false;
        return switch (round.getPhase()) {
            case PLAYER_TURNS -> modes.get(round.getCurrentPlayerId()) != Mode.HUMAN;
            case INSURANCE -> modes.get(roundPlayers.get(insuranceIndex).getId()) != Mode.HUMAN;
            default -> false;
        };
    }

    private void scheduleBot() {
        if (botTurn()) botTimer.restart();
    }

    private void botStep() {
        if (!botTurn()) return;
        if (round.getPhase() == RoundPhase.INSURANCE) {
            round.declineInsurance(roundPlayers.get(insuranceIndex).getId());
            selectInsurancePlayer();
            return;
        }
        PlayerId id = round.getCurrentPlayerId();
        int index = round.getCurrentHandIndex();
        BotContext context = new BotContext(round.getHandViews(id).get(index),
                round.getVisibleDealerCards().getFirst(), round.getAvailableActions(), round.getRules());
        bot(id).chooseAction(context, id, index).execute(round);
    }

    private void selectInsurancePlayer() {
        insuranceIndex = 0;
        if (round.getPhase() != RoundPhase.INSURANCE) return;
        var decisions = round.snapshot().insuranceDecisions();
        while (decisions.get(roundPlayers.get(insuranceIndex).getId().value()).status().isDecided()) {
            insuranceIndex++;
        }
    }

    private void observe(Card card) {
        counter.observe(card);
        seen.add(card);
    }

    // Восстановленная раздача владеет собственными экземплярами Player и Shoe.
    private void syncRestoredRound() {
        RoundSnapshot state = round.snapshot();
        shoe = Shoe.fromSnapshot(state.shoe());
        roundPlayers = state.players().stream().map(Player::fromSnapshot).toList();
        if (counted) return;
        for (Player updated : roundPlayers) {
            for (int i = 0; i < players.size(); i++) {
                if (players.get(i).getId().equals(updated.getId())) {
                    players.set(i, updated);
                    break;
                }
            }
        }
    }

    private void fileDialog(boolean opening, boolean export) {
        botTimer.stop();
        try {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("Сохранения JSON", "json"));
            chooser.setDialogTitle(opening ? "Открыть стол, раздачу или повтор"
                    : export ? "Экспорт журнала раздачи" : "Сохранить стол");
            if (!opening) chooser.setSelectedFile(new java.io.File(export ? "replay.json" : "table.json"));
            int answer = opening ? chooser.showOpenDialog(this) : chooser.showSaveDialog(this);
            if (answer != JFileChooser.APPROVE_OPTION) return;
            Path path = chooser.getSelectedFile().toPath();
            if (opening) {
                if (isRoundActive() && JOptionPane.showConfirmDialog(this,
                        "Заменить текущую раздачу?", "Открытие", JOptionPane.YES_NO_OPTION)
                        != JOptionPane.YES_OPTION) return;
                restore(TableFile.read(path, seed));
                guarded(this::publishEvents);
                append("Открыт файл " + path.getFileName());
                return;
            }
            if (!path.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".json")) {
                path = Path.of(path + ".json");
            }
            if (Files.exists(path) && JOptionPane.showConfirmDialog(this,
                    "Заменить существующий файл?", "Сохранение", JOptionPane.YES_NO_OPTION)
                    != JOptionPane.YES_OPTION) return;
            if (export) new GameSaveService().saveReplay(initial, round, path);
            else tableFile().write(path);
            append("Сохранено в " + path.toAbsolutePath());
        } catch (IOException | RuntimeException e) {
            error("Проверьте путь и содержимое JSON.\\n" + e.getMessage());
        } finally {
            scheduleBot();
        }
    }

    private TableFile tableFile() {
        var seats = players.stream().map(p -> new TableFile.Seat(
                p.snapshot(), bets.get(p.getId()), modes.get(p.getId()))).toList();
        return new TableFile(seed, roundNumber, nextId, shuffles, seen, seats, rules, round.snapshot(), initial);
    }

    private void restore(TableFile data) {
        // Проверяем файл до замены текущего стола.
        var loaded = BlackjackRound.fromSnapshot(data.round());
        if (data.initial() != null) {
            var replayed = new ReplayService().replay(new ReplayData(data.initial(), loaded.getEvents()));
            if (!replayed.snapshot().equals(data.round())) {
                throw new IllegalArgumentException("Позиция не совпадает с журналом.");
            }
        }
        var state = data.round();
        int decks = state.shoe().deckCount();
        List<Card> known = new ArrayList<>(data.seen());
        if (state.phase() != RoundPhase.FINISHED) {
            known.addAll(state.dealerCards());
            state.hands().values().forEach(list -> list.forEach(hand -> known.addAll(hand.cards())));
        }
        known.addAll(state.shoe().cards());
        new ShoeSnapshot(known, decks);
        Random generator = data.restoreRandom();

        random = generator;
        seed = data.seed();
        seedText.setText("Зерно: " + seed);
        seedText.setToolTipText(seedText.getText());
        shuffles.clear();
        shuffles.addAll(data.shuffles());
        seen.clear();
        counter.reset(decks);
        data.seen().forEach(this::observe);
        rules = data.rules();
        round = loaded;
        roundNumber = data.number();
        initial = data.initial();
        restored = true;
        counted = state.phase() == RoundPhase.FINISHED;
        players.clear();
        bets.clear();
        modes.clear();
        nextId = data.nextId();
        for (TableFile.Seat seat : data.seats()) {
            Player player = Player.fromSnapshot(seat.player());
            players.add(player);
            bets.put(player.getId(), seat.bet());
            modes.put(player.getId(), seat.mode());
        }
        syncRestoredRound();
        resetLog();
        selectInsurancePlayer();
        journal.setText("");
        append("Раздача №" + roundNumber + " • восстановлена из файла");
    }

    private boolean isRoundActive() {
        return round != null
                && round.getPhase() != RoundPhase.FINISHED;
    }

    private JPanel cardSection(
            String title, List<Card> cards, boolean hidden) {

        JPanel section = new JPanel(new BorderLayout(0, 6)) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(
                        Integer.MAX_VALUE,
                        getPreferredSize().height
                );
            }
        };

        section.setOpaque(false);
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.setBorder(
                BorderFactory.createEmptyBorder(0, 0, 14, 0)
        );

        section.add(whiteLabel(title), BorderLayout.NORTH);

        JPanel row = new JPanel(UiScale.wrappingCards());
        row.setOpaque(false);

        for (Card card : cards) {
            row.add(cardFace(card));
        }

        if (hidden) {
            row.add(cardFace(null));
        }

        section.add(row, BorderLayout.CENTER);
        return section;
    }

    private JLabel cardFace(Card card) {
        JLabel label = new JLabel("?", SwingConstants.CENTER);

        label.setPreferredSize(new Dimension(
                scaling.px(80),
                scaling.px(112)
        ));

        label.setOpaque(true);
        label.setFont(
                new Font(Font.SERIF, Font.BOLD, 32)
        );

        label.setBorder(
                BorderFactory.createLineBorder(
                        new Color(190, 190, 190),
                        1,
                        true
                )
        );

        label.setBackground(
                card == null
                        ? new Color(37, 56, 110)
                        : Color.WHITE
        );
        label.setForeground(Color.WHITE);

        if (card != null) {
            String rank = switch (card.rank()) {
                case ACE -> "Т";
                case KING -> "К";
                case QUEEN -> "Д";
                case JACK -> "В";
                default -> Integer.toString(
                        card.rank().getValue()
                );
            };

            String suit = switch (card.suit()) {
                case SPADES -> "♠";
                case HEARTS -> "♥";
                case DIAMONDS -> "♦";
                case CLUBS -> "♣";
            };

            label.setText(
                    "<html><center>"
                            + rank + "<br>" + suit
                            + "</center></html>"
            );

            label.setForeground(
                    card.suit() == Suit.HEARTS
                            || card.suit() == Suit.DIAMONDS
                            ? new Color(185, 30, 45)
                            : new Color(25, 25, 25)
            );

            label.setToolTipText(
                    ConsoleText.cards(List.of(card))
            );
        }

        return label;
    }

    private JTextArea whiteLabel(String text) {
        int width = boardScroll == null
                ? getWidth() - scaling.px(420)
                : boardScroll.getViewport().getWidth()
                - scaling.px(40);

        JTextArea label = new JTextArea(text);

        label.setEditable(false);
        label.setFocusable(false);
        label.setOpaque(false);
        label.setLineWrap(true);
        label.setWrapStyleWord(true);
        label.setForeground(Color.WHITE);

        label.setFont(
                new Font(Font.SANS_SERIF, Font.BOLD, 15)
        );

        label.setSize(
                Math.max(200, width),
                Short.MAX_VALUE
        );

        return label;
    }

    private Money money(String text, boolean positive) {
        try {
            Money value = new Money(
                    new BigDecimal(text.trim().replace(',', '.'))
            );

            if (positive && value.amount().signum() == 0) {
                throw new IllegalArgumentException();
            }

            return value;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    positive
                            ? "Введите сумму больше нуля."
                            : "Введите неотрицательную сумму."
            );
        }
    }

    private void append(String text) {
        journal.append(text + System.lineSeparator());
        journal.setCaretPosition(
                journal.getDocument().getLength()
        );
    }

    private void error(String text) {
        JOptionPane.showMessageDialog(
                this,
                text,
                "Не удалось выполнить действие",
                JOptionPane.ERROR_MESSAGE
        );
    }
}