package org.example.blackjack.ui;

import org.example.blackjack.model.*;
import org.example.blackjack.simulation.*;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.ExecutionException;

/** Сравнение правил стола. Вычисления выполняются вне потока событий Swing. */
final class SimulationWindow extends JFrame {
    private final JSpinner count = new JSpinner(new SpinnerNumberModel(1_000_000, 1, 10_000_000, 10000));
    private final JSpinner threads = new JSpinner(new SpinnerNumberModel(
            Math.min(64, Runtime.getRuntime().availableProcessors()), 1, 64, 1));
    private final JTextField seed = new JTextField("42", 9);
    private final JButton run = new JButton("Сравнить");
    private final JButton stop = new JButton("Остановить");
    private final JLabel message = new JLabel("6 колод   •   Базовая ставка 10   •   Серия до 10 000 раздач");
    private final JProgressBar progress = new JProgressBar(0, 5);
    private final DefaultTableModel rows = new DefaultTableModel(
            new String[]{"Вариант", "Раздач", "Рук", "Прибыль казино", "Доля казино",
                    "1 поток, мс", "Пул, мс", "Ускорение", "Совпадение"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private volatile boolean stopping;
    private record Experiment(String title, TableRules rules, boolean hiLo) {}

    SimulationWindow() {
        super("Блэкджек  •  Сравнение стратегий");
        JPanel root = new JPanel(new BorderLayout(12, 14));
        root.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        setContentPane(root);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 2));
        for (JComponent c : List.of(new JLabel("Раздач"), count, new JLabel("Потоков"),
                threads, new JLabel("Зерно"), seed, run, stop)) {
            controls.add(c);
        }
        JPanel heading = new JPanel(new BorderLayout(8, 10));
        JLabel title = new JLabel("Сравнение правил и ставок");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        title.setForeground(new Color(24, 83, 68));
        heading.add(title, BorderLayout.NORTH);
        heading.add(controls);
        root.add(heading, BorderLayout.NORTH);
        run.setBackground(new Color(22, 97, 78));
        run.setForeground(Color.WHITE);
        progress.setForeground(new Color(22, 97, 78));
        JTable table = new JTable(rows);
        table.setRowHeight(39);
        table.setShowVerticalLines(false);
        table.setGridColor(new Color(215, 223, 224));
        table.setSelectionBackground(new Color(198, 228, 217));
        table.setSelectionForeground(Color.BLACK);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value,
                                                           boolean selected, boolean focus, int row, int column) {
                super.getTableCellRendererComponent(t, value, selected, focus, row, column);
                setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 5));
                setHorizontalAlignment(column == 0 ? LEFT : CENTER);
                if (!selected) {
                    setBackground(row % 2 == 0 ? Color.WHITE : new Color(241, 247, 246));
                    setForeground(column == 8 ? ("Да".equals(value)
                            ? new Color(17, 107, 73) : Color.RED) : new Color(32, 54, 65));
                }
                if (column == 4 || column == 7) setFont(t.getFont().deriveFont(Font.BOLD));
                return this;
            }
        });
        table.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(0).setPreferredWidth(185);
        table.getColumnModel().getColumn(3).setPreferredWidth(125);
        table.getTableHeader().setReorderingAllowed(false);
        root.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout(6, 8));
        bottom.add(message);
        bottom.add(progress, BorderLayout.SOUTH);
        root.add(bottom, BorderLayout.SOUTH);
        stop.setEnabled(false);
        stop.addActionListener(e -> {
            stopping = true;
            stop.setEnabled(false);
            message.setText("Остановка после текущего прогона…");
        });
        run.addActionListener(e -> launch());
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        setMinimumSize(new Dimension(920, 390));
        setSize(1150, 430);
        setLocationRelativeTo(null);
    }

    @Override
    public void dispose() {
        stopping = true;
        super.dispose();
    }

    private void launch() {
        long value;
        try {
            count.commitEdit();
            threads.commitEdit();
            value = Long.parseLong(seed.getText().trim());
        } catch (NumberFormatException | java.text.ParseException ex) {
            JOptionPane.showMessageDialog(this, "Проверьте количество раздач, потоки и зерно.");
            return;
        }
        int rounds = (int) count.getValue();
        int workers = (int) threads.getValue();
        rows.setRowCount(0);
        stopping = false;
        setRunning(true);
        progress.setValue(0);
        message.setText("Прогрев JVM…");
        new SwingWorker<Void, Object[]>() {
            @Override
            protected Void doInBackground() throws Exception {
                var service = new ParallelSimulationService();
                Money bet = new Money(BigDecimal.TEN);
                var warm = new SimulationConfig(Math.min(50_000, rounds), 6, bet, TableRules.DEFAULT, value, false);
                service.runSequential(warm, 10_000);
                if (stopping) return null;
                service.runParallel(warm, 10_000, workers);
                var standard = new BigDecimal("2.5");
                var variants = List.of(
                        new Experiment("Стандартные", TableRules.DEFAULT, false),
                        new Experiment("Добор на мягких 17", new TableRules(standard, true, true), false),
                        new Experiment("Выплата 6:5", new TableRules(new BigDecimal("2.2"), false, true), false),
                        new Experiment("Без сдачи", new TableRules(standard, false, false), false),
                        new Experiment("Хай-Лоу", TableRules.DEFAULT, true));
                for (Experiment option : variants) {
                    if (stopping) break;
                    SwingUtilities.invokeLater(() -> {
                        if (!stopping) message.setText("Идет сравнение • " + option.title());
                    });
                    var config = new SimulationConfig(rounds, 6, bet, option.rules(), value, option.hiLo());
                    long start = System.nanoTime();
                    var first = service.runSequential(config, 10_000);
                    long sequential = System.nanoTime() - start;
                    if (stopping) break;
                    start = System.nanoTime();
                    var second = service.runParallel(config, 10_000, workers);
                    long parallel = System.nanoTime() - start;
                    boolean equal = stats(first).equals(stats(second));
                    publish(new Object[]{option.title(), rounds, first.getHands(),
                            first.getCasinoProfit().toPlainString(), String.format("%.4f%%", first.getHouseEdge()),
                            String.format("%.2f", sequential / 1e6), String.format("%.2f", parallel / 1e6),
                            String.format("%.2f×", (double) sequential / Math.max(1, parallel)), equal ? "Да" : "Нет"});
                    if (!equal) throw new IllegalStateException("Результаты прогонов различаются");
                }
                return null;
            }

            @Override
            protected void process(List<Object[]> data) {
                data.forEach(rows::addRow);
                progress.setValue(rows.getRowCount());
            }

            @Override
            protected void done() {
                setRunning(false);
                try {
                    get();
                    message.setText(stopping ? "Остановлено" : "Готово  •  Доля казино рассчитана от первоначальных ставок");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    message.setText("Прервано");
                } catch (ExecutionException ex) {
                    message.setText("Ошибка вычисления • " + ex.getCause().getMessage());
                }
            }
        }.execute();
    }

    private void setRunning(boolean running) {
        for (JComponent c : List.of(run, count, seed, threads)) c.setEnabled(!running);
        stop.setEnabled(running);
    }

    private static List<?> stats(SimulationResult r) {
        return List.of(r.getRounds(), r.getHands(), r.getWins(), r.getLosses(), r.getPushes(),
                r.getBlackjacks(), r.getSurrenders(), r.getInitialBets(), r.getTotalBets(), r.getTotalPayouts());
    }
}
