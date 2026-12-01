package alsclinic.patient;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * A block of consecutive samples read from the device (by default 1 second of data).
 *
 * Time reference: sample k of this block was taken at
 *   acquisitionStart + (firstSampleIndex + k) / samplingRateHz seconds.
 *
 * @param acquisitionStart  instant the acquisition started (same for every block of a session)
 * @param firstSampleIndex  index of the first sample of this block since acquisition start
 * @param samplingRateHz    sampling frequency
 * @param channels          what each row of {@code raw} is
 * @param raw               raw ADC values, raw[channel][sample], 0..1023
 * @param droppedFrames     frames lost in Bluetooth before/inside this block (from sequence numbers)
 */
public record SignalBlock(Instant acquisitionStart,
                          long firstSampleIndex,
                          int samplingRateHz,
                          List<AcquisitionChannel> channels,
                          int[][] raw,
                          int droppedFrames) {

    /**
     * Returns the number of samples in the first channel.
     *
     * @return samples per channel, or zero when there are no channels
     */
    public int sampleCount() {
        return raw.length == 0 ? 0 : raw[0].length;
    }

    /**
     * Calculates the first sample's timestamp from the sample index and rate.
     *
     * @return time of the first sample
     */
    public Instant firstSampleTime() {
        long nanos = Math.round(firstSampleIndex * 1e9 / samplingRateHz);
        return acquisitionStart.plus(Duration.ofNanos(nanos));
    }

    /**
     * Finds the raw samples for the first channel of the requested sensor type.
     *
     * @param sensor sensor type to look up
     * @return the underlying sample array, or {@code null} if the sensor is absent
     */
    public int[] rawOf(SensorType sensor) {
        for (int c = 0; c < channels.size(); c++) {
            if (channels.get(c).sensor() == sensor) {
                return raw[c];
            }
        }
        return null;
    }

    /**
     * Converts samples from the first channel of the requested sensor type.
     *
     * @param sensor sensor type to look up
     * @return samples in the sensor's physical unit, or {@code null} if the sensor is absent
     */
    public double[] physicalOf(SensorType sensor) {
        int[] r = rawOf(sensor);
        return r == null ? null : sensor.toPhysical(r);
    }
}
