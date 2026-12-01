package alsclinic.patient;

import bitalino.BITalinoException;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs one monitoring-session acquisition:
 * reads the signal source block by block (1 s per block by default) and hands each
 * block to a listener (e.g. the code that sends a MEASUREMENT message to the server).
 *
 * The acquisition ends when:
 *  - the configured duration is reached            -> DURATION_REACHED
 *  - the patient calls {@link #requestStop()}       -> STOPPED_BY_PATIENT
 *  - the device disconnects / stops sending data    -> DEVICE_ERROR
 *  - the listener fails (e.g. server unreachable)   -> SEND_ERROR
 *
 * Blocks already handed to the listener are never touched again, so a failure in the
 * middle of a session does not affect data that was already sent and stored.
 * The source is always stopped at the end; it is NOT closed (the caller owns it).
 */
public class AcquisitionRecorder {
    /** Reasons why a recording can end. */
    public enum EndReason {
        /** The recording reached its configured duration. */
        DURATION_REACHED,
        /** The patient requested an early stop. */
        STOPPED_BY_PATIENT,
        /** The source failed to start or read samples. */
        DEVICE_ERROR,
        /** The listener reported an I/O failure. */
        SEND_ERROR
    }

    /**
     * Receives a block each time the recorder reads samples from the source.
     */
    @FunctionalInterface
    public interface BlockListener {
        /**
         * Processes a block of acquired samples.
         *
         * @param block acquired sample block
         * @throws IOException if the block cannot be processed or sent
         */
        void onBlock(SignalBlock block) throws IOException;
    }

    /**
     * Summary of a completed acquisition.
     *
     * @param reason reason the recording ended
     * @param start time the recorder began the acquisition attempt
     * @param end time the recording finished
     * @param samplesPerChannel number of samples read per channel
     * @param droppedFrames number of missing frames reported by the blocks
     * @param error acquisition or listener failure, or {@code null} on success
     */
    public record Result(EndReason reason, Instant start, Instant end,
                         long samplesPerChannel, long droppedFrames, Exception error) {
        /**
         * Checks whether the recording reached its duration or was stopped by the patient.
         *
         * @return {@code true} if the recording ended for either reason
         */
        public boolean isSuccessful() {
            return reason == EndReason.DURATION_REACHED || reason == EndReason.STOPPED_BY_PATIENT;
        }
    }

    private final AtomicBoolean stopRequested = new AtomicBoolean(false);
    private final double blockSeconds;

    /**
     * Creates a recorder that reads one second of samples per block by default.
     */
    public AcquisitionRecorder() {
        this(1.0);
    }

    /**
     * Creates a recorder with a configurable block duration.
     *
     * @param blockSeconds target number of seconds of samples per full block
     * @throws IllegalArgumentException if the block duration is zero or negative
     */
    public AcquisitionRecorder(double blockSeconds) {
        if (blockSeconds <= 0) {
            throw new IllegalArgumentException("Block length must be positive");
        }
        this.blockSeconds = blockSeconds;
    }

    /**
     * Requests a stop before the next block is read. This method can be called
     * from another thread.
     */
    public void requestStop() {
        stopRequested.set(true);
    }

    /**
     * Reads blocks from the source and passes them to the listener in order.
     *
     * @param source open signal source
     * @param maxDuration target recording duration, or {@code null} to omit the duration limit
     * @param listener callback that receives each block
     * @return recording outcome, sample counts, and any acquisition or listener error
     */
    public Result record(SignalSource source, Duration maxDuration, BlockListener listener) {
        stopRequested.set(false);
        int fs = source.getSamplingRateHz();
        int blockSize = Math.max(1, (int) Math.round(blockSeconds * fs));
        long targetSamples = maxDuration == null
                ? Long.MAX_VALUE
                : Math.max(1, maxDuration.toMillis() * fs / 1000);

        Instant start = Instant.now();
        long samples = 0;
        long dropped = 0;
        EndReason reason;
        Exception error = null;

        try {
            source.start();
            while (true) {
                if (stopRequested.get()) {
                    reason = EndReason.STOPPED_BY_PATIENT;
                    break;
                }
                if (samples >= targetSamples) {
                    reason = EndReason.DURATION_REACHED;
                    break;
                }
                int n = (int) Math.min(blockSize, targetSamples - samples);
                SignalBlock block = source.read(n);
                samples += block.sampleCount();
                dropped += block.droppedFrames();
                listener.onBlock(block);
            }
        } catch (BITalinoException e) {
            reason = EndReason.DEVICE_ERROR;
            error = e;
        } catch (IOException e) {
            reason = EndReason.SEND_ERROR;
            error = e;
        } finally {
            source.stop();
        }
        return new Result(reason, start, Instant.now(), samples, dropped, error);
    }
}
