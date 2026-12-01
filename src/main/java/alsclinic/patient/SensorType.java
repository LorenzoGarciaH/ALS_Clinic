package alsclinic.patient;

/**
 * Sensors used to convert their raw Bitalino values
 * into physical units.
 *
 * Transfer function from the Bitalino sensor datasheets:
 *   value = ((ADC / 2^n) - 1/2) * VCC / G_sensor
 * with n = 10 bits, VCC = 3.3 V.
 */
public enum SensorType {
    /**
     * Electromyography sensor.
     */
    EMG("EMG", 0, 1009.0, 1e3, "mV"),
    /**
     * Electrocardiography sensor.
     */
    ECG("ECG", 1, 1100.0, 1e3, "mV"),
    /**
     * Electroencephalography sensor.
     */
    EEG("EEG", 3, 41782.0, 1e6, "uV");

    /**
     * Sensor supply voltage in volts.
     */
    public static final double VCC = 3.3;
    /**
     * Resolution in bits of the analog inputs used for acquisition.
     */
    public static final int ADC_BITS = 10;
    private static final double ADC_RANGE = 1 << ADC_BITS; // 1024

    private final String label;
    private final int defaultAnalogInput;
    private final double gain;
    private final double unitScale;
    private final String unit;

    SensorType(String label, int defaultAnalogInput, double gain, double unitScale, String unit) {
        this.label = label;
        this.defaultAnalogInput = defaultAnalogInput;
        this.gain = gain;
        this.unitScale = unitScale;
        this.unit = unit;
    }

    /**
     * Returns the sensor label.
     *
     * @return short sensor label
     */
    public String getLabel() { return label; }

    /**
     * Returns the default analog input for this sensor.
     *
     * @return zero-based input index from 0 for A1 to 3 for A4
     */
    public int getDefaultAnalogInput() { return defaultAnalogInput; }

    /**
     * Returns the gain used in the sensor's conversion formula.
     *
     * @return sensor gain
     */
    public double getGain() { return gain; }

    /**
     * Returns the unit used for converted samples.
     *
     * @return {@code mV} or {@code uV}
     */
    public String getUnit() { return unit; }

    /**
     * Converts a raw ADC sample into the sensor's physical unit.
     *
     * @param adc raw ADC value from 0 to 1023
     * @return converted sample
     */
    public double toPhysical(int adc) {
        return ((adc / ADC_RANGE) - 0.5) * VCC / gain * unitScale;
    }

    /**
     * Converts an array of raw ADC samples into the sensor's physical unit.
     *
     * @param adc raw ADC samples
     * @return new array of converted samples
     */
    public double[] toPhysical(int[] adc) {
        double[] out = new double[adc.length];
        for (int i = 0; i < adc.length; i++) {
            out[i] = toPhysical(adc[i]);
        }
        return out;
    }
}
