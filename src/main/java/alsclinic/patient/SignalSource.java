package alsclinic.patient;

import bitalino.BITalinoException;

import java.util.List;

/**
 * Something that produces physiological samples: the real Bitalino
 * ({@link BitalinoManager}) or a simulator ({@link SimulatedSignalSource})
 * used to test several concurrent patients without hardware.
 */
public interface SignalSource extends AutoCloseable {

    /**
     * Returns the configured sampling frequency.
     *
     * @return samples per channel per second
     */
    int getSamplingRateHz();

    /**
     * Returns the configured acquisition channels.
     *
     * @return channels in sample row order
     */
    List<AcquisitionChannel> getChannels();

    /**
     * Starts acquiring samples.
     *
     * @throws BITalinoException if acquisition cannot start
     */
    void start() throws BITalinoException;

    /**
     * Blocks until {@code nSamples} samples per channel are available.
     *
     * @param nSamples number of samples to read per channel
     * @return acquired sample block
     * @throws BITalinoException if the request is invalid or acquisition fails
     */
    SignalBlock read(int nSamples) throws BITalinoException;

    /** Stops acquiring (never throws; safe if already stopped). */
    void stop();

    /** Releases the device (never throws; safe to call twice). */
    @Override
    void close();
}
