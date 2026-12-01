package alsclinic.patient;

import bitalino.Bitalino;
import bitalino.BITalinoErrorTypes;
import bitalino.BITalinoException;

import java.time.Instant;
import java.util.List;
import java.util.Random;

/**
 * Synthetic Bitalino for testing (e.g. several patient clients at once).
 * Produces raw 10-bit values centred on 512, in real time:
 *  - EMG: baseline noise with a muscle-contraction burst every few seconds
 *  - EEG: ~10 Hz alpha rhythm plus noise
 *  - ECG: a simple periodic beat at ~70 bpm
 *
 * Use {@code disconnectAfterSeconds} to simulate the device being switched off.
 * The data is synthetic and has no clinical meaning.
 */
public class SimulatedSignalSource implements SignalSource {

    private final int samplingRateHz;
    private final List<AcquisitionChannel> channels;
    private final double disconnectAfterSeconds;
    private final Random random = new Random();

    private Instant acquisitionStart;
    private long samplesRead;
    private boolean acquiring;
    private boolean closed;

    /**
     * Creates a simulator that runs until it is stopped or closed.
     *
     * @param samplingRateHz sampling frequency in hertz
     * @param channels channels to simulate
     * @throws IllegalArgumentException if the rate is unsupported or the channel list is null or empty
     */
    public SimulatedSignalSource(int samplingRateHz, List<AcquisitionChannel> channels) {
        this(samplingRateHz, channels, -1);
    }

    /**
     * Creates a simulator with an optional simulated disconnection.
     *
     * @param samplingRateHz sampling frequency of 1, 10, 100, or 1000 Hz
     * @param channels channels to simulate
     * @param disconnectAfterSeconds elapsed acquisition time after which a read fails,
     *        or a nonpositive value to disable simulated disconnections
     * @throws IllegalArgumentException if the rate is unsupported or the channel list is null or empty
     */
    public SimulatedSignalSource(int samplingRateHz, List<AcquisitionChannel> channels, double disconnectAfterSeconds) {
        if (!Bitalino.isSupportedSamplingRate(samplingRateHz)) {
            throw new IllegalArgumentException("Sampling rate must be 1, 10, 100 or 1000 Hz");
        }
        if (channels == null || channels.isEmpty()) {
            throw new IllegalArgumentException("At least one channel is required");
        }
        this.samplingRateHz = samplingRateHz;
        this.channels = List.copyOf(channels);
        this.disconnectAfterSeconds = disconnectAfterSeconds;
    }

    @Override
    public int getSamplingRateHz() {
        return samplingRateHz;
    }

    @Override
    public List<AcquisitionChannel> getChannels() {
        return channels;
    }

    @Override
    public void start() throws BITalinoException {
        if (closed) throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED);
        acquisitionStart = Instant.now();
        samplesRead = 0;
        acquiring = true;
    }

    @Override
    public SignalBlock read(int nSamples) throws BITalinoException {
        if (closed) throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED);
        if (!acquiring) throw new BITalinoException(BITalinoErrorTypes.DEVICE_NOT_IN_ACQUISITION_MODE);
        if (nSamples <= 0) throw new BITalinoException(BITalinoErrorTypes.INVALID_PARAMETER);

        // behave like the real device: data arrives in real time
        try {
            Thread.sleep(nSamples * 1000L / samplingRateHz);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BITalinoException(BITalinoErrorTypes.LOST_COMMUNICATION, e);
        }

        double elapsed = (samplesRead + nSamples) / (double) samplingRateHz;
        if (disconnectAfterSeconds > 0 && elapsed > disconnectAfterSeconds) {
            acquiring = false;
            throw new BITalinoException(BITalinoErrorTypes.LOST_COMMUNICATION);
        }

        int[][] raw = new int[channels.size()][nSamples];
        for (int i = 0; i < nSamples; i++) {
            double t = (samplesRead + i) / (double) samplingRateHz;
            for (int c = 0; c < channels.size(); c++) {
                raw[c][i] = clamp(512 + synth(channels.get(c).sensor(), t));
            }
        }
        SignalBlock block = new SignalBlock(acquisitionStart, samplesRead, samplingRateHz, channels, raw, 0);
        samplesRead += nSamples;
        return block;
    }

    private double synth(SensorType type, double t) {
        return switch (type) {
            case EMG -> {
                boolean burst = (t % 4.0) > 2.5 && (t % 4.0) < 3.5; // 1 s contraction every 4 s
                yield random.nextGaussian() * (burst ? 120 : 8);
            }
            case EEG -> 60 * Math.sin(2 * Math.PI * 10 * t) + random.nextGaussian() * 20;
            case ECG -> {
                double phase = (t % (60.0 / 70)) / (60.0 / 70);
                yield 250 * Math.exp(-Math.pow((phase - 0.3) / 0.015, 2))
                        + 40 * Math.exp(-Math.pow((phase - 0.55) / 0.06, 2))
                        + random.nextGaussian() * 4;
            }
        };
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(1023, Math.round(v)));
    }

    @Override
    public void stop() {
        acquiring = false;
    }

    @Override
    public void close() {
        acquiring = false;
        closed = true;
    }
}
