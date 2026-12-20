package org.example.blackjack.simulation;

import java.util.ArrayList;
import java.util.List;

/**
 * Фабрика независимых серий симуляции.
 */
public final class SimulationBatchFactory {

    private SimulationBatchFactory() {
    }

    /**
     * Разделяет симуляцию на независимые серии.
     * Каждая серия получает собственное зерно генератора.
     *
     * @param config общие настройки симуляции
     * @param batchSize максимальное количество раздач в серии
     * @return неизменяемый список настроек серий
     * @throws IllegalArgumentException если настройки null или размер серии не положительный
     */
    public static List<SimulationConfig> createBatches(SimulationConfig config, int batchSize) {

        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }

        if (batchSize <= 0) {
            throw new IllegalArgumentException("batch size must be positive");
        }

        List<SimulationConfig> batches = new ArrayList<>();

        int remainingRounds = config.roundCount();
        int batchIndex = 0;

        while (remainingRounds > 0) {
            int size = Math.min(batchSize, remainingRounds);
            SimulationConfig newConfig = new SimulationConfig(size, config.deckCount(), config.baseBet(), config.rules(), config.seed() + batchIndex, config.useHiLo());
            remainingRounds -= size;
            batchIndex++;
            batches.add(newConfig);
        }
        return List.copyOf(batches);
    }
}