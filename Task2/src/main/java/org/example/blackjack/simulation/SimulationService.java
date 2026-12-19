package org.example.blackjack.simulation;

/**
 * Сервис однопоточной симуляции блэкджека.
 */
public class SimulationService {

    /**
     * Создает сервис симуляции.
     */
    public SimulationService() {
    }

    /**
     * Проводит указанное количество раздач.
     *
     * @param config настройки симуляции
     * @return накопленная статистика
     * @throws IllegalArgumentException если настройки null
     */
    public SimulationResult run(SimulationConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }

        SimulationResult simulationResult = new SimulationResult();
        RoundSimulator roundSimulator = new RoundSimulator(config);

        for (int i = 0; i < config.roundCount(); i++) {
            roundSimulator.simulate(simulationResult);
        }

        return simulationResult;
    }
}