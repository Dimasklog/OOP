package org.example.blackjack.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Сервис последовательного и параллельного
 * выполнения серий симуляции.
 */
public class ParallelSimulationService {

    private final SimulationService service = new SimulationService();

    /**
     * Создает сервис выполнения серий симуляции.
     */
    public ParallelSimulationService() {
    }

    /**
     * Последовательно выполняет серии симуляции.
     *
     * @param config настройки симуляции
     * @param batchSize максимальное количество раздач в серии
     * @return общая статистика симуляции
     * @throws IllegalArgumentException если настройки null или размер серии не положительный
     */
    public SimulationResult runSequential(SimulationConfig config, int batchSize) {

        List<SimulationConfig> batches = SimulationBatchFactory.createBatches(config, batchSize);

        List<SimulationResult> results = new ArrayList<>();

        for (SimulationConfig batch : batches) {
            results.add(service.run(batch));
        }

        return aggregate(results);
    }

    /**
     * Выполняет серии симуляции на пуле потоков.
     *
     * @param config настройки симуляции
     * @param batchSize максимальное количество раздач в серии
     * @param threadCount количество потоков
     * @return общая статистика симуляции
     * @throws IllegalArgumentException если настройки null, размер серии или количество потоков не положительное
     * @throws InterruptedException если ожидание результата прервано
     * @throws ExecutionException если при выполнении задачи возникло исключение
     */
    public SimulationResult runParallel(SimulationConfig config, int batchSize, int threadCount) throws InterruptedException, ExecutionException {
        if (threadCount <= 0) {
            throw new IllegalArgumentException("thread count must be positive");
        }

        List<SimulationConfig> batches = SimulationBatchFactory.createBatches(config, batchSize);

        List<Future<SimulationResult>> futures = new ArrayList<>();

        List<SimulationResult> results = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(threadCount)) {

            for (SimulationConfig batch : batches) {
                Callable<SimulationResult> task = () -> service.run(batch);

                futures.add(pool.submit(task));
            }

            for (Future<SimulationResult> future : futures) {
                results.add(future.get());
            }
        }

        return aggregate(results);
    }

    private SimulationResult aggregate(List<SimulationResult> results) {

        return results.stream().collect(SimulationResult::new, SimulationResult::merge, SimulationResult::merge);
    }
}