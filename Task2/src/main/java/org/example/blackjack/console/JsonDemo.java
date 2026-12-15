package org.example.blackjack.console;

import org.example.blackjack.model.*;
import org.example.blackjack.model.snapshot.RoundSnapshot;
import org.example.blackjack.persistence.GameSaveService;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

/**
 * Демонстрация сохранения, загрузки
 * и воспроизведения раздачи.
 */
public class JsonDemo {

    /**
     * Запускает демонстрацию работы с JSON.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        try {
            demonstrate();
        } catch (IOException e) {
            System.out.println("Ошибка работы с файлом: "
                    + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.out.println("Некорректные данные: "
                    + e.getMessage());
        }
    }

    private static void demonstrate() throws IOException {
        Path directory = Path.of("saves");
        Files.createDirectories(directory);

        Path saveFile = directory.resolve("save.json");
        Path replayFile = directory.resolve("replay.json");

        GameSaveService service = new GameSaveService();

        PlayerId id = new PlayerId(1);

        Player player = new Player(
                id, "Иван", new Money(new BigDecimal("100")));

        Shoe shoe = new Shoe(1, new Random(10));

        BlackjackRound round = new BlackjackRound(
                List.of(player), shoe);

        RoundSnapshot initialState = round.snapshot();

        System.out.println("Создана новая раздача.");

        round.placeBet(id, new Money(BigDecimal.TEN));
        round.start();

        System.out.println("Начальная раздача выполнена.");

        round.split(id, 0);

        System.out.println("Игрок разделил пару.");
        System.out.println("Количество рук: "
                + round.getHandViews(id).size());

        service.save(round, saveFile);

        System.out.println("Игра сохранена.");
        System.out.println("Файл: " + saveFile.toAbsolutePath());

        BlackjackRound loaded = service.load(saveFile);

        System.out.println("Игра загружена.");

        System.out.println("Состояния совпадают: "
                + round.snapshot().equals(loaded.snapshot()));

        System.out.println("Продолжаем загруженную игру.");

        loaded.stand(id, 0);
        loaded.doubleDown(id, 1);

        loaded.playDealer();
        loaded.settle();

        System.out.println("Раздача завершена.");

        service.saveReplay(initialState, loaded, replayFile);

        System.out.println("Журнал сохранен.");
        System.out.println("Файл: " + replayFile.toAbsolutePath());

        BlackjackRound replayed = service.loadReplay(replayFile);

        System.out.println("Раздача воспроизведена.");

        System.out.println("Результаты воспроизведения совпадают: "
                + loaded.snapshot().equals(replayed.snapshot()));

        System.out.println("Количество событий: "
                + replayed.getEvents().size());

        System.out.println("Итоговый баланс: "
                + replayed.snapshot().players().getFirst()
                .balance().amount().toPlainString());
    }
}