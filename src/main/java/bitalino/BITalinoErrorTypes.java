package bitalino;


/**
 * BITalino driver error categories with numeric codes and display messages.
 */
public enum BITalinoErrorTypes {
    /**
     * The device is disconnected or its connection could not be established.
     */
    BT_DEVICE_NOT_CONNECTED (0, "Bluetooth Device not connected"),
    /**
     * The communication port could not be initialized.
     */
    PORT_COULD_NOT_BE_OPENED (1,"The communication port could not be initialized. The provided parameters could not be set."),
    /**
     * The device is already acquiring.
     */
    DEVICE_NOT_IDLE (2,"Device not in idle mode"),
    /**
     * The device is idle when acquisition is required.
     */
    DEVICE_NOT_IN_ACQUISITION_MODE (3,"Device not is acquisition mode"),
    /**
     * The specified sampling rate is unsupported.
     */
    SAMPLING_RATE_NOT_DEFINED (4,"The Sampling Rate chose cannot be set in Bitalino. Choose 1000,100,10 or 1"),
    /**
     * Communication with the device failed.
     */
    LOST_COMMUNICATION (5, "The Computer lost communication"),
    /**
     * An operation received an invalid parameter.
     */
    INVALID_PARAMETER (6,"INVALID_PARAMETER"),
    /**
     * The threshold is outside the allowed range.
     */
    THRESHOLD_NOT_VALID (7, "The threshold value must be between 0 and 63"),
    /**
     * The analog input selection is invalid.
     */
    ANALOG_CHANNELS_NOT_VALID (8, "The number of analog channels available are between 0 and 5"),
    /**
     * Acquisition data could not be decoded.
     */
    INCORRECT_DECODE (9, "Incorrect data to be decoded"),
    /**
     * The digital channel selection is invalid.
     */
    DIGITAL_CHANNELS_NOT_VALID (10, "To set the digital outputs, the input array must have 4 items, one for each channel."),
    /**
     * The Bluetooth MAC address is invalid.
     */
    MACADDRESS_NOT_VALID (11, "MAC address not valid."),
    /**
     * No matching error category was found.
     */
    UNDEFINED (12,"UNDEFINED ERROR"),
    /**
     * The acquisition read exceeded its time limit.
     */
    ACQUISITION_TIMEOUT(13,"Acquisition timed out");


    private final int value;
    private final String name;
    BITalinoErrorTypes (int value, String name)
    {
        this.value = value;
        this.name = name;
    }

    /**
     * Returns the numeric code for this error category.
     *
     * @return numeric error code
     */
    public int getValue()
    {
        return value;
    }

    /**
     * Returns the display message for this error category.
     *
     * @return error message
     */
    public String getName()
    {
        return name;
    }

    /**
     * Looks up an error category by numeric code.
     *
     * @param val numeric error code
     * @return the matching category, or {@link #UNDEFINED} if none matches
     */
    public static final BITalinoErrorTypes getType(int val)
    {
        for (BITalinoErrorTypes t : BITalinoErrorTypes.values())
        {
            if (t.getValue()==val)
                return t;
        }
        return UNDEFINED;
    }

    /**
     * Looks up an error category by exact display message.
     *
     * @param val error message to match
     * @return the matching category, or {@link #UNDEFINED} if none matches
     */
    public static final BITalinoErrorTypes getType(String val)
    {
        for (BITalinoErrorTypes t : BITalinoErrorTypes.values())
        {
            if (t.getName().equals(val))
                return t;
        }
        return UNDEFINED;
    }
}
