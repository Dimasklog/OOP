package org.example;

import org.example.blackjack.model.*;
import org.example.blackjack.model.enums.ActionType;
import org.example.blackjack.model.enums.RoundPhase;
import org.example.blackjack.persistence.GameSaveService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты сохранения и загрузки раздачи.
 */
class GameSaveServiceTests {

    @TempDir
    Path tempDir;

    private final GameSaveService service = new GameSaveService();
    private final PlayerId id = new PlayerId(1);
    private final Player player = new Player(id, "Иван", money("100"));
    private final Money bet = money("10");

    /**
     * После сохранения создается непустой файл.
     */
    @Test
    void saveFileTest() throws IOException {
        BlackjackRound round = start(10);
        Path file = tempDir.resolve("save.json");

        service.save(round, file);

        assertTrue(Files.exists(file));
        assertTrue(Files.size(file) > 0);
    }

    /**
     * Состояние раздачи сохраняется без потерь.
     */
    @Test
    void saveAndLoadTest() throws IOException {
        BlackjackRound round = start(10);

        BlackjackRound restored = saveAndLoad(round);

        assertEquals(round.snapshot(), restored.snapshot());
    }

    /**
     * После загрузки создается новый объект раздачи.
     */
    @Test
    void newRoundTest() throws IOException {
        BlackjackRound round = start(10);

        BlackjackRound restored = saveAndLoad(round);

        assertNotSame(round, restored);
    }

    /**
     * Сохранение до начала раздачи.
     */
    @Test
    void bettingPhaseTest() throws IOException {
        Shoe shoe = new Shoe(1, new Random(10));
        BlackjackRound round = new BlackjackRound(List.of(player), shoe);

        BlackjackRound restored = saveAndLoad(round);

        assertEquals(RoundPhase.BETTING, restored.getPhase());
        assertEquals(round.snapshot(), restored.snapshot());
    }

    /**
     * Сохранение после ставки не приводит
     * к повторному списанию денег.
     */
    @Test
    void balanceTest() throws IOException {
        BlackjackRound round = start(10);

        BlackjackRound restored = saveAndLoad(round);

        assertEquals(money("90"),
                restored.snapshot().players().getFirst().balance());
    }

    /**
     * После загрузки сохраняется порядок карт башмака.
     */
    @Test
    void shoeOrderTest() throws IOException {
        BlackjackRound round = start(10);

        BlackjackRound restored = saveAndLoad(round);

        assertEquals(round.snapshot().shoe(),
                restored.snapshot().shoe());
    }

    /**
     * После загрузки сохраняется журнал событий.
     */
    @Test
    void eventsTest() throws IOException {
        BlackjackRound round = start(10);
        round.stand(id, 0);

        BlackjackRound restored = saveAndLoad(round);

        assertEquals(round.getEvents(), restored.getEvents());
    }

    /**
     * После загрузки можно продолжить раздачу
     * с тем же результатом.
     */
    @Test
    void continueRoundTest() throws IOException {
        BlackjackRound round = start(10);

        BlackjackRound restored = saveAndLoad(round);

        round.hit(id, 0);
        restored.hit(id, 0);

        assertEquals(round.snapshot(), restored.snapshot());
    }

    /**
     * После загрузки сохраняется возможность разделить пару.
     */
    @Test
    void splitAfterLoadTest() throws IOException {
        BlackjackRound round = start(10);

        BlackjackRound restored = saveAndLoad(round);

        assertTrue(restored.getAvailableActions()
                .contains(ActionType.SPLIT));

        restored.split(id, 0);

        assertEquals(2, restored.getHandViews(id).size());
    }

    /**
     * Сохранение раздачи после разделения пары.
     */
    @Test
    void saveAfterSplitTest() throws IOException {
        BlackjackRound round = start(10);
        round.split(id, 0);

        BlackjackRound restored = saveAndLoad(round);

        assertEquals(round.snapshot(), restored.snapshot());
        assertEquals(2, restored.getHandViews(id).size());
    }

    /**
     * Сохранение завершенной раздачи.
     */
    @Test
    void finishedRoundTest() throws IOException {
        BlackjackRound round = start(26);
        round.settle();

        BlackjackRound restored = saveAndLoad(round);

        assertEquals(RoundPhase.FINISHED, restored.getPhase());
        assertEquals(round.snapshot(), restored.snapshot());
    }

    /**
     * Сохранение нестандартных правил стола.
     */
    @Test
    void customRulesTest() throws IOException {
        TableRules rules =
                new TableRules(new BigDecimal("2.2"), true, false);

        Shoe shoe = new Shoe(1, new Random(10));

        BlackjackRound round =
                new BlackjackRound(List.of(player), shoe, rules);

        BlackjackRound restored = saveAndLoad(round);

        assertEquals(rules, restored.getRules());
    }

    /**
     * Нельзя сохранить раздачу null.
     */
    @Test
    void nullRoundTest() {
        Path file = tempDir.resolve("save.json");

        assertThrows(IllegalArgumentException.class,
                () -> service.save(null, file));
    }

    /**
     * Путь сохранения не может быть null.
     */
    @Test
    void nullSavePathTest() {
        BlackjackRound round = start(10);

        assertThrows(IllegalArgumentException.class,
                () -> service.save(round, null));
    }

    /**
     * Путь загрузки не может быть null.
     */
    @Test
    void nullLoadPathTest() {
        assertThrows(IllegalArgumentException.class,
                () -> service.load(null));
    }

    /**
     * Загрузка несуществующего файла вызывает исключение.
     */
    @Test
    void missingFileTest() {
        Path file = tempDir.resolve("missing.json");

        assertThrows(IOException.class,
                () -> service.load(file));
    }

    /**
     * Поврежденный JSON вызывает исключение.
     */
    @Test
    void invalidJsonTest() throws IOException {
        Path file = tempDir.resolve("save.json");

        Files.writeString(file, "{ invalid json }");

        assertThrows(IOException.class,
                () -> service.load(file));
    }

    /**
     * Загрузка пустого файла вызывает исключение.
     */
    @Test
    void emptyFileTest() throws IOException {
        Path file = tempDir.resolve("save.json");

        Files.createFile(file);

        assertThrows(IOException.class,
                () -> service.load(file));
    }

    private BlackjackRound start(long seed) {
        Shoe shoe = new Shoe(1, new Random(seed));
        BlackjackRound round = new BlackjackRound(List.of(player), shoe);

        round.placeBet(id, bet);
        round.start();

        return round;
    }

    private BlackjackRound saveAndLoad(BlackjackRound round)
            throws IOException {

        Path file = tempDir.resolve("save.json");

        service.save(round, file);

        return service.load(file);
    }

    private Money money(String value) {
        return new Money(new BigDecimal(value));
    }
}