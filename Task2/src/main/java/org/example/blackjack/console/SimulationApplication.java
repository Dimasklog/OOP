package org.example.blackjack.console;

import org.example.blackjack.model.Money;
import org.example.blackjack.model.TableRules;
import org.example.blackjack.simulation.ParallelSimulationService;
import org.example.blackjack.simulation.SimulationConfig;
import org.example.blackjack.simulation.SimulationResult;

import java.math.BigDecimal;
import java.util.concurrent.ExecutionException;

/**
 * Консольное приложение для проведения симуляций блэкджека.
 * Сравнивает время выполнения и преимущество казино
 * при различных правилах стола.
 */
public final class SimulationApplication {

    private static final int ROUND_COUNT = 1_000_000;
    private static final int BATCH_SIZE = 10_000;
    private static final int DECK_COUNT = 6;
    private static final long SEED = 42L;

    private static final int THREAD_COUNT =
            Runtime.getRuntime().availableProcessors();

    private static final Money BASE_BET =
            new Money(BigDecimal.TEN);

    private SimulationApplication() {
    }

    /**
     * Запускает сравнение симуляций.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        ParallelSimulationService service = new ParallelSimulationService();

        try {
            printSettings();
            warmUp(service);
            runExperiment(
                    service,
                    "Стандартные правила",
                    TableRules.DEFAULT,
                    false
            );

            runExperiment(
                    service,
                    "Дилер добирает на мягких 17",
                    new TableRules(
                            new BigDecimal("2.5"), true, true
                    ),
                    false
            );

            runExperiment(
                    service,
                    "Выплата за блэкджек 6:5",
                    new TableRules(
                            new BigDecimal("2.2"), false, true
                    ),
                    false
            );

            runExperiment(
                    service,
                    "Сдача запрещена",
                    new TableRules(
                            new BigDecimal("2.5"), false, false
                    ),
                    false
            );

            runExperiment(
                    service,
                    "Стратегия ставок Хай-Лоу",
                    TableRules.DEFAULT,
                    true
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Симуляция была прервана.");
        } catch (ExecutionException e) {
            System.err.println("Ошибка выполнения задачи: " + e.getCause());
        }
    }

    private static void printSettings() {
        System.out.println("========================================");
        System.out.println("       СИМУЛЯЦИЯ БЛЭКДЖЕКА");
        System.out.println("========================================");

        System.out.println("Количество раздач: " + ROUND_COUNT);
        System.out.println("Размер серии: " + BATCH_SIZE);
        System.out.println("Количество колод: " + DECK_COUNT);
        System.out.println("Количество потоков: " + THREAD_COUNT);
        System.out.println("Зерно: " + SEED);
        System.out.println("Базовая ставка: " + BASE_BET.amount().toPlainString());
    }

    private static void warmUp(ParallelSimulationService service)
            throws InterruptedException, ExecutionException {

        System.out.println("\nПрогрев JVM...");

        SimulationConfig config = new SimulationConfig(
                50_000,
                DECK_COUNT,
                BASE_BET,
                TableRules.DEFAULT,
                SEED,
                false
        );

        service.runSequential(config, BATCH_SIZE);
        service.runParallel(config, BATCH_SIZE, THREAD_COUNT);

        System.out.println("Прогрев завершен.");
    }

    private static void runExperiment(
            ParallelSimulationService service,
            String name,
            TableRules rules,
            boolean useHiLo
    ) throws InterruptedException, ExecutionException {

        System.out.println();
        System.out.println("========================================");
        System.out.println(name);
        System.out.println("========================================");

        SimulationConfig config = new SimulationConfig(
                ROUND_COUNT,
                DECK_COUNT,
                BASE_BET,
                rules,
                SEED,
                useHiLo
        );

        System.out.println("Однопоточная симуляция...");

        long start = System.nanoTime();

        SimulationResult sequentialResult = service.runSequential(config, BATCH_SIZE);

        long sequentialTime = System.nanoTime() - start;

        System.out.println("Многопоточная симуляция...");

        start = System.nanoTime();

        SimulationResult parallelResult = service.runParallel(config, BATCH_SIZE, THREAD_COUNT);

        long parallelTime = System.nanoTime() - start;

        boolean equal = areResultsEqual(sequentialResult, parallelResult);

        System.out.println();
        System.out.println("Совпадение результатов: " + (equal ? "Да" : "Нет"));

        if (!equal) {
            throw new IllegalStateException("sequential and parallel results differ");
        }

        printStatistics(parallelResult);
        printTime(sequentialTime, parallelTime);
    }

    private static boolean areResultsEqual(
            SimulationResult first,
            SimulationResult second
    ) {
        return first.getRounds() == second.getRounds()
                && first.getHands() == second.getHands()
                && first.getWins() == second.getWins()
                && first.getLosses() == second.getLosses()
                && first.getPushes() == second.getPushes()
                && first.getBlackjacks() == second.getBlackjacks()
                && first.getSurrenders() == second.getSurrenders()
                && first.getInitialBets()
                .compareTo(second.getInitialBets()) == 0
                && first.getTotalBets()
                .compareTo(second.getTotalBets()) == 0
                && first.getTotalPayouts()
                .compareTo(second.getTotalPayouts()) == 0;
    }

    private static void printStatistics(SimulationResult result) {
        System.out.println();
        System.out.println("------------ Статистика ------------");

        System.out.println("Раздач: " + result.getRounds());
        System.out.println("Сыграно рук: " + result.getHands());
        System.out.println("Побед: " + result.getWins());
        System.out.println("Поражений: " + result.getLosses());
        System.out.println("Ничьих: " + result.getPushes());
        System.out.println("Блэкджеков: " + result.getBlackjacks());
        System.out.println("Сдач: " + result.getSurrenders());

        System.out.println();

        System.out.println("Первоначальные ставки: "
                + result.getInitialBets().toPlainString());

        System.out.println("Общая сумма ставок: "
                + result.getTotalBets().toPlainString());

        System.out.println("Общая сумма выплат: "
                + result.getTotalPayouts().toPlainString());

        System.out.println("Прибыль казино: "
                + result.getCasinoProfit().toPlainString());

        System.out.printf(
                "Преимущество казино: %.4f%%%n",
                result.getHouseEdge()
        );
    }

    private static void printTime(long sequentialTime, long parallelTime) {
        double sequentialMillis = sequentialTime / 1_000_000.0;
        double parallelMillis = parallelTime / 1_000_000.0;

        System.out.println();
        System.out.println("---------- Время выполнения ----------");

        System.out.printf("Однопоточный прогон: %.2f мс%n", sequentialMillis);

        System.out.printf("Многопоточный прогон: %.2f мс%n", parallelMillis);

        if (parallelTime > 0) {
            double speedup = (double) sequentialTime / parallelTime;

            System.out.printf("Ускорение: %.2f раз%n", speedup);
        }
    }
}