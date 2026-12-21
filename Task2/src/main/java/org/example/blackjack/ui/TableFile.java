package org.example.blackjack.ui;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.blackjack.model.*;
import org.example.blackjack.model.enums.RoundPhase;
import org.example.blackjack.model.events.BetPlacedEvent;
import org.example.blackjack.model.snapshot.*;
import org.example.blackjack.replay.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;

/** Состояние стола. Снимок модели дополнен настройками участников и счетом до раздачи. */
record TableFile(long seed, int number, long nextId, List<Integer> shuffles, List<Card> seen,
                 List<Seat> seats, TableRules rules, RoundSnapshot round, RoundSnapshot initial) {
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    enum Mode {
        HUMAN("Человек"), FIXED("Бот · фикс."), HILO("Бот · Хай-Лоу");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    record Seat(PlayerSnapshot player, Money bet, Mode mode) {
        Seat {
            if (player == null || bet == null || bet.amount().signum() <= 0 || mode == null) {
                throw new IllegalArgumentException("Некорректный участник.");
            }
        }
    }

    TableFile {
        seats = List.copyOf(seats);
        seen = List.copyOf(seen);
        shuffles = List.copyOf(shuffles);
        if (rules == null || number < 1 || round == null || round.phase() == RoundPhase.BETTING) {
            throw new IllegalArgumentException("Нужна раздача после выдачи карт.");
        }
        Set<PlayerId> ids = new HashSet<>();
        for (Seat seat : seats) {
            if (!ids.add(seat.player().id())) {
                throw new IllegalArgumentException("Повторный ID игрока.");
            }
        }
        if (round.phase() != RoundPhase.FINISHED) {
            var participants = seats.stream().map(Seat::player)
                    .filter(p -> round.hands().containsKey(p.id().value())).toList();
            if (!participants.equals(round.players()) || !rules.equals(round.rules())) {
                throw new IllegalArgumentException("Состав стола или правила не совпадают.");
            }
        }
        long total = 0;
        for (int decks : shuffles) {
            if (decks < 1 || (total += decks) > 1_000_000) {
                throw new IllegalArgumentException("Ошибка истории перемешиваний.");
            }
        }
        if (seen.size() > 52L * round.shoe().deckCount()) {
            throw new IllegalArgumentException("Ошибка счета карт.");
        }
    }

    void write(Path file) throws IOException {
        Path tmp = Files.createTempFile(file.toAbsolutePath().getParent(), "table-", ".tmp");
        try {
            JSON.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), this);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    // Принимаем также стандартные save.json и replay.json из JsonDemo.
    static TableFile read(Path file, long seed) throws IOException {
        var node = JSON.readTree(file.toFile());
        if (node.has("seats")) {
            return JSON.treeToValue(node, TableFile.class);
        }
        RoundSnapshot start = null;
        RoundSnapshot saved;
        if (node.has("initialState")) {
            ReplayData data = JSON.treeToValue(node, ReplayData.class);
            start = data.initialState();
            saved = new ReplayService().replay(data).snapshot();
        } else {
            saved = JSON.treeToValue(node, RoundSnapshot.class);
        }
        Map<PlayerId, Money> bets = new HashMap<>();
        for (var event : saved.events()) {
            if (event instanceof BetPlacedEvent e) {
                bets.put(e.playerId(), e.bet());
            }
        }
        List<Seat> seats = saved.players().stream().map(p -> new Seat(p,
                bets.getOrDefault(p.id(), new Money(BigDecimal.TEN)), Mode.HUMAN)).toList();
        return new TableFile(seed, 1, 100, List.of(), List.of(), seats, saved.rules(), saved, start);
    }

    // В игре генератор расходуется только при перемешивании башмака.
    Random restoreRandom() {
        Random random = new Random(seed);
        for (int decks : shuffles) {
            new Shoe(decks, random);
        }
        return random;
    }
}
