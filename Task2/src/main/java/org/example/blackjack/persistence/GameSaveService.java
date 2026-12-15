package org.example.blackjack.persistence;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.example.blackjack.model.BlackjackRound;
import org.example.blackjack.model.snapshot.RoundSnapshot;
import org.example.blackjack.replay.ReplayData;
import org.example.blackjack.replay.ReplayService;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Сервис сохранения и загрузки состояния раздачи
 * и журнала воспроизведения.
 */
public class GameSaveService {

    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Создает сервис сохранения и загрузки.
     */
    public GameSaveService() {
    }

    /**
     * Сохраняет текущее состояние раздачи в JSON-файл.
     *
     * @param round сохраняемая раздача
     * @param path путь к файлу
     * @throws IllegalArgumentException если раздача или путь null
     * @throws IOException если произошла ошибка записи
     */
    public void save(BlackjackRound round, Path path) throws IOException {

        if (round == null) {
            throw new IllegalArgumentException("round must not be null");
        }

        write(round.snapshot(), path);
    }

    /**
     * Загружает состояние раздачи из JSON-файла.
     *
     * @param path путь к файлу
     * @return восстановленная раздача
     * @throws IllegalArgumentException если путь null
     *                                  или состояние раздачи некорректно
     * @throws IOException если произошла ошибка чтения
     *                     или преобразования JSON
     */
    public BlackjackRound load(Path path) throws IOException {
        RoundSnapshot snapshot = read(path, RoundSnapshot.class);

        return BlackjackRound.fromSnapshot(snapshot);
    }

    /**
     * Сохраняет начальное состояние и журнал событий
     * для последующего воспроизведения раздачи.
     *
     * @param initialState начальное состояние до приема ставок
     * @param round текущая раздача
     * @param path путь к файлу
     * @throws IllegalArgumentException если данные некорректны
     *                                  или воспроизведение дает другую позицию
     * @throws IOException если произошла ошибка записи
     */
    public void saveReplay(RoundSnapshot initialState, BlackjackRound round, Path path) throws IOException {

        if (round == null) {
            throw new IllegalArgumentException("round must not be null");
        }

        ReplayData data = new ReplayData(
                initialState, round.getEvents());

        ReplayService replayService = new ReplayService();

        BlackjackRound replayed = replayService.replay(data);

        if (!replayed.snapshot().equals(round.snapshot())) {
            throw new IllegalArgumentException("wrong initial state");
        }

        write(data, path);
    }

    /**
     * Загружает журнал событий и воспроизводит раздачу.
     *
     * @param path путь к файлу
     * @return воспроизведенная раздача
     * @throws IllegalArgumentException если путь null или журнал некорректен
     * @throws IOException если произошла ошибка чтения или преобразования JSON
     */
    public BlackjackRound loadReplay(Path path)
            throws IOException {

        ReplayData data = read(path, ReplayData.class);

        ReplayService replayService = new ReplayService();

        return replayService.replay(data);
    }

    private void write(Object data, Path path) throws IOException {
        if (path == null || path.toAbsolutePath().getParent() == null) {
            throw new IllegalArgumentException("invalid file path");
        }

        Path tempFile = Files.createTempFile(
                path.toAbsolutePath().getParent(),
                "blackjack-", ".tmp");

        try {
            try (BufferedWriter writer = Files.newBufferedWriter(tempFile)) {

                mapper.writerWithDefaultPrettyPrinter().writeValue(writer, data);
            }

            Files.move(tempFile, path, StandardCopyOption.REPLACE_EXISTING);

        } finally {
            Files.deleteIfExists(tempFile);
        }
    }

    private <T> T read(Path path, Class<T> type)
            throws IOException {

        if (path == null) {
            throw new IllegalArgumentException("path must not be null");
        }

        try (BufferedReader reader = Files.newBufferedReader(path)) {
            T result = mapper.readValue(reader, type);

            if (result == null) {
                throw new IOException("empty JSON object");
            }

            return result;
        }
    }
}