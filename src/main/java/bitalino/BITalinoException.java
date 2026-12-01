package bitalino;

/**
 * Reports a BITalino operation failure with a driver error category.
 */
public class BITalinoException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Numeric code initialized from the error category.
     */
    public int code;

    /**
     * Error category associated with this exception.
     *
     * @serial
     */
    private final BITalinoErrorTypes errorType;

    /**
     * Creates an exception for the specified error category.
     *
     * @param errorType category that supplies the code and message
     */
    public BITalinoException(BITalinoErrorTypes errorType) {
        this(errorType, null);
    }

    /**
     * Creates an exception and preserves its underlying cause.
     *
     * @param errorType category that supplies the code and message
     * @param cause underlying failure, or {@code null} if there is none
     */
    public BITalinoException(BITalinoErrorTypes errorType, Throwable cause) {
        super(errorType.getName(), cause);
        this.errorType = errorType;
        this.code = errorType.getValue();
    }

    /**
     * Returns the driver error category.
     *
     * @return error category assigned when this exception was created
     */
    public BITalinoErrorTypes getErrorType() {
        return errorType;
    }
}
