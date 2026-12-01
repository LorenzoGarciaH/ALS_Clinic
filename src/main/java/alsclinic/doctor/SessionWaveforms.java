package alsclinic.doctor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Displays the ECG and EMG blocks returned in a successful session history response.
 */
final class SessionWaveforms implements AutoCloseable {
    private static final Color RECORDED = new Color(22, 87, 152);
    private static final Color SIMULATED = new Color(172, 74, 16);

    // Accessed only on the Swing event dispatch thread.
    private JFrame window;

    /**
     * Opens a waveform window while the console menu remains available.
     *
     * @param response server response to the history request
     * @param sessionId session identifier used in the window title
     */
    void show(JsonObject response, String sessionId) {
        if (!"OK".equals(text(response, "status"))) {
            return;
        }
        List<Block> blocks = readBlocks(response);
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println(blocks.isEmpty() ? "No plottable ECG or EMG samples in this session."
                    : "A graphical desktop is required to display the session waveforms.");
            return;
        }
        System.out.println("Opening Session waveforms in a separate window. Select ECG or EMG there.");
        SwingUtilities.invokeLater(() -> showWindow(blocks, sessionId));
    }

    /**
     * Disposes of the waveform window when the doctor application exits.
     */
    @Override
    public void close() {
        if (!GraphicsEnvironment.isHeadless()) {
            SwingUtilities.invokeLater(this::disposeWindow);
        }
    }

    private static List<Block> readBlocks(JsonObject response) {
        List<Block> blocks = new ArrayList<>();
        JsonElement history = response.get("history");
        if (history == null || !history.isJsonArray()) {
            return blocks;
        }
        for (JsonElement entry : history.getAsJsonArray()) {
            if (!entry.isJsonObject()) {
                continue;
            }
            JsonObject record = entry.getAsJsonObject();
            if ("MEASUREMENT".equals(text(record, "type"))) {
                Block block = readBlock(record);
                if (block != null) {
                    blocks.add(block);
                }
            }
        }
        return blocks;
    }

    private static Block readBlock(JsonObject record) {
        String signal = text(record, "signalType");
        String channel = text(record, "channel");
        String unit = text(record, "unit");
        JsonElement simulated = record.get("simulated");
        JsonElement samples = record.get("samples");
        if (!("ECG".equals(signal) || "EMG".equals(signal)) || channel.isBlank() || unit.isBlank()
                || simulated == null || !simulated.isJsonPrimitive()
                || !simulated.getAsJsonPrimitive().isBoolean()
                || samples == null || !samples.isJsonArray() || samples.getAsJsonArray().isEmpty()) {
            return null;
        }
        try {
            Instant start = Instant.parse(text(record, "firstSampleAt"));
            int rate = integer(record.get("samplingRateHz"));
            if (rate <= 0) {
                return null;
            }
            int[] values = new int[samples.getAsJsonArray().size()];
            for (int i = 0; i < values.length; i++) {
                values[i] = integer(samples.getAsJsonArray().get(i));
            }
            return new Block(new Trace(signal, channel, unit), start, rate, simulated.getAsBoolean(), values);
        } catch (DateTimeParseException | IllegalArgumentException | ArithmeticException e) {
            // Older or malformed records can lack the metadata needed to position the samples.
            return null;
        }
    }

    private static String text(JsonObject object, String field) {
        JsonElement value = object.get(field);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                ? value.getAsString() : "";
    }

    private static int integer(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected an integer");
        }
        return value.getAsBigDecimal().intValueExact();
    }

    private void showWindow(List<Block> blocks, String sessionId) {
        disposeWindow();
        window = new JFrame("Session waveforms - " + sessionId);
        window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        if (blocks.isEmpty()) {
            window.add(new JLabel("No plottable ECG or EMG samples in this session.", JLabel.CENTER));
            window.setSize(440, 150);
        } else {
            window.add(createTabs(blocks));
            window.pack();
        }
        window.setLocationRelativeTo(null);
        window.setVisible(true);
        window.toFront();
    }

    private void disposeWindow() {
        if (window != null) {
            window.dispose();
            window = null;
        }
    }

    private static JTabbedPane createTabs(List<Block> blocks) {
        Instant origin = blocks.stream().map(Block::start).min(Instant::compareTo).orElseThrow();
        double end = blocks.stream().mapToDouble(block -> block.timeAt(origin, block.samples.length - 1))
                .max().orElseThrow();
        JTabbedPane tabs = new JTabbedPane();
        for (String signal : List.of("ECG", "EMG")) {
            Map<Trace, List<Block>> traces = new LinkedHashMap<>();
            for (Block block : blocks) {
                if (signal.equals(block.trace.signal)) {
                    traces.computeIfAbsent(block.trace, trace -> new ArrayList<>()).add(block);
                }
            }
            if (!traces.isEmpty()) {
                JPanel plots = new JPanel();
                plots.setLayout(new BoxLayout(plots, BoxLayout.Y_AXIS));
                traces.forEach((trace, series) -> plots.add(new Plot(trace, series, origin, end > 0 ? end : 1)));
                JScrollPane scroll = new JScrollPane(plots);
                scroll.setPreferredSize(new Dimension(900, 420));
                tabs.addTab(signal, scroll);
            }
        }
        return tabs;
    }

    private record Trace(String signal, String channel, String unit) {
    }

    private record Block(Trace trace, Instant start, int rate, boolean simulated, int[] samples) {
        double offsetFrom(Instant origin) {
            Duration elapsed = Duration.between(origin, start);
            return elapsed.getSeconds() + elapsed.getNano() / 1_000_000_000.0;
        }

        double timeAt(Instant origin, int index) {
            return offsetFrom(origin) + index / (double) rate;
        }
    }

    private static final class Plot extends JPanel {
        private final Trace trace;
        private final List<Block> blocks;
        private final Instant origin;
        private final double end;
        private final double minimum;
        private final double maximum;
        private final boolean hasRecorded;
        private final boolean hasSimulated;

        Plot(Trace trace, List<Block> blocks, Instant origin, double end) {
            this.trace = trace;
            this.blocks = blocks;
            this.origin = origin;
            this.end = end;
            int low = blocks.stream().flatMapToInt(block -> Arrays.stream(block.samples)).min().orElseThrow();
            int high = blocks.stream().flatMapToInt(block -> Arrays.stream(block.samples)).max().orElseThrow();
            double padding = Math.max(1, (high - (double) low) * 0.05);
            minimum = low - padding;
            maximum = high + padding;
            hasRecorded = blocks.stream().anyMatch(block -> !block.simulated);
            hasSimulated = blocks.stream().anyMatch(Block::simulated);
            setBackground(Color.WHITE);
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(840, 360));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int left = 95;
                int top = 56;
                int width = getWidth() - left - 36;
                int height = getHeight() - top - 60;
                if (width <= 0 || height <= 0) {
                    return;
                }
                g.setColor(Color.DARK_GRAY);
                g.drawString(trace.signal + " - " + trace.channel, left, 24);
                g.drawString("ADC_COUNTS".equals(trace.unit) ? "ADC counts" : trace.unit, 12, 45);
                if (hasRecorded) {
                    g.setColor(RECORDED);
                    g.drawString("Recorded", left + 140, 24);
                }
                if (hasSimulated) {
                    g.setColor(SIMULATED);
                    g.drawString("Simulated", left + (hasRecorded ? 220 : 140), 24);
                }
                drawAxes(g, left, top, width, height);
                g.clipRect(left, top, width + 1, height + 1);
                for (Block block : blocks) {
                    drawBlock(g, block, left, top, width, height);
                }
            } finally {
                g.dispose();
            }
        }

        private void drawAxes(Graphics2D g, int left, int top, int width, int height) {
            for (int tick = 0; tick <= 5; tick++) {
                double fraction = tick / 5.0;
                int x = left + (int) Math.round(width * fraction);
                int y = top + (int) Math.round(height * (1 - fraction));
                g.setColor(new Color(225, 230, 235));
                g.drawLine(x, top, x, top + height);
                g.drawLine(left, y, left + width, y);
                g.setColor(Color.DARK_GRAY);
                String seconds = String.format(Locale.ROOT, end < 0.1 ? "%.4f" : "%.2f", end * fraction);
                g.drawString(seconds, x - g.getFontMetrics().stringWidth(seconds) / 2, top + height + 20);
                String value = String.format(Locale.ROOT, "%.1f", minimum + (maximum - minimum) * fraction);
                g.drawString(value, left - g.getFontMetrics().stringWidth(value) - 8, y + 4);
            }
            g.drawRect(left, top, width, height);
            g.drawString("Elapsed time (s)", left + width / 2 - 45, top + height + 43);
        }

        private void drawBlock(Graphics2D g, Block block, int left, int top, int width, int height) {
            g.setColor(block.simulated ? SIMULATED : RECORDED);
            Path2D line = new Path2D.Double();
            double offset = block.offsetFrom(origin);
            for (int i = 0; i < block.samples.length; i++) {
                double x = left + (offset + i / (double) block.rate) / end * width;
                double y = top + (maximum - block.samples[i]) / (maximum - minimum) * height;
                if (i == 0) {
                    line.moveTo(x, y);
                } else {
                    line.lineTo(x, y);
                }
            }
            if (block.samples.length == 1) {
                g.fillOval((int) Math.round(left + offset / end * width) - 2,
                        (int) Math.round(top + (maximum - block.samples[0]) / (maximum - minimum) * height) - 2,
                        5, 5);
            } else {
                g.draw(line);
            }
        }
    }
}
