package alsclinic.patient;

import bitalino.BITalinoException;

import java.time.Duration;
import java.util.List;
import java.util.Scanner;

/**
 * Stand-alone test of the Bitalino acquisition (no server needed).
 *
 * Run with the MAC address as program argument:
 *   BitalinoCheck 20:16:02:14:75:76     -> real device, 10 s at 1000 Hz
 *
 * Press Enter at any time to stop early (tests manual stop).
 * Prints one line per second with the mean and range of each signal in physical units.
 */
public class BitalinoCheck {

    private static final int SAMPLING_RATE_HZ = 1000;
    private static final Duration DURATION = Duration.ofSeconds(10);

    /**
     * Runs a short acquisition and prints signal statistics for each block.
     *
     * @param args command-line arguments, with the device Bluetooth MAC address first
     */
    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Give the BITalino MAC address as program argument, e.g. 20:16:02:14:75:76");
            return;
        }
        String target = args[0];
        List<AcquisitionChannel> channels = List.of(
                AcquisitionChannel.of(SensorType.EMG),  // A1
                AcquisitionChannel.of(SensorType.ECG)); // A2

        for (AcquisitionChannel ch : channels) {
            System.out.printf("%s on %s (%s), %d Hz%n",
                    ch.sensor().getLabel(), ch.inputName(), ch.sensor().getUnit(), SAMPLING_RATE_HZ);
        }

        SignalSource source;
        try {
            System.out.println("Connecting to BITalino " + target + " ...");
            source = new BitalinoManager(target, SAMPLING_RATE_HZ, channels);
        } catch (BITalinoException e) {
            System.out.println("Could not connect to BITalino: " + e.getMessage());
            System.out.println("Check that it is switched on, paired in Bluetooth settings, and the MAC address is right.");
            return;
        }

        AcquisitionRecorder recorder = new AcquisitionRecorder();
        Thread stopper = new Thread(() -> {
            try {
                new Scanner(System.in).nextLine();
                recorder.requestStop();
            } catch (RuntimeException ignored) {
                // no console input: run until the time limit
            }
        });
        stopper.setDaemon(true);
        stopper.start();
        System.out.println("Recording " + DURATION.toSeconds() + " s. Press Enter to stop early.");

        try (source) {
            AcquisitionRecorder.Result result = recorder.record(source, DURATION, block -> {
                StringBuilder line = new StringBuilder(String.format("t=%5.1fs",
                        block.firstSampleIndex() / (double) block.samplingRateHz()));
                for (AcquisitionChannel ch : block.channels()) {
                    double[] v = block.physicalOf(ch.sensor());
                    double min = Double.MAX_VALUE, max = -Double.MAX_VALUE, sum = 0;
                    for (double x : v) { min = Math.min(min, x); max = Math.max(max, x); sum += x; }
                    line.append(String.format("  %s mean=%8.3f range=[%8.3f, %8.3f] %s",
                            ch.sensor().getLabel(), sum / v.length, min, max, ch.sensor().getUnit()));
                }
                if (block.droppedFrames() > 0) {
                    line.append("  (dropped frames: ").append(block.droppedFrames()).append(')');
                }
                System.out.println(line);
            });

            System.out.println("Ended: " + result.reason()
                    + " | samples per channel: " + result.samplesPerChannel()
                    + " | dropped frames: " + result.droppedFrames());
            if (result.error() != null) {
                System.out.println("Problem: " + result.error().getMessage());
            }
        }
    }
}
