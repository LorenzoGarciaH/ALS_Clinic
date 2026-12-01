package alsclinic.patient;

/**
 * One acquired signal: which sensor it is and which Bitalino analog input it is plugged into.
 *
 * @param sensor      sensor type (gives label, unit and conversion)
 * @param analogInput 0-based analog input, 0 = A1 ... 3 = A4 (only the 10-bit inputs are allowed)
 */
public record AcquisitionChannel(SensorType sensor, int analogInput) {

    /**
     * Creates a channel for a sensor on a 10-bit analog input.
     *
     * @param sensor sensor assigned to the input
     * @param analogInput zero-based analog input index from 0 to 3
     * @throws IllegalArgumentException if the sensor is null or the input is outside this range
     */
    public AcquisitionChannel {
        if (sensor == null) {
            throw new IllegalArgumentException("Sensor type is required");
        }
        if (analogInput < 0 || analogInput > 3) {
            throw new IllegalArgumentException(
                    "Analog input must be A1..A4 (0..3); A5/A6 are 6-bit and not supported here");
        }
    }

    /**
     * Creates a channel on the sensor's default analog input.
     *
     * @param sensor sensor assigned to the input
     * @return channel configured for the sensor's default input
     * @throws NullPointerException if the sensor is null
     */
    public static AcquisitionChannel of(SensorType sensor) {
        return new AcquisitionChannel(sensor, sensor.getDefaultAnalogInput());
    }

    /**
     * Returns the label printed for the analog input.
     *
     * @return input label from {@code A1} to {@code A4}
     */
    public String inputName() {
        return "A" + (analogInput + 1);
    }
}
