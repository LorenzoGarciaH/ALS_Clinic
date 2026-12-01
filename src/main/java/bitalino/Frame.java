package bitalino;


/**
 * One acquisition frame returned by {@link Bitalino#read(int)}.
 */
public class Frame {
    /**
     * Four-bit cyclic redundancy check value.
     */
    public int CRC;

    /**
     * Four-bit sequence number that increments from 0 to 15 and wraps to 0.
     * Gaps can indicate lost frames.
     */
    public int seq;

    /**
     * Analog samples in acquisition order. The first four positions hold 10-bit
     * values and the remaining positions hold 6-bit values.
     */
    public int [] analog = new int[6];

    /**
     * Digital port states, where 0 is low and 1 is high. The original BITalino
     * reports I1, I2, I3, and I4. BITalino (r)evolution reports I1, I2, O1, and O2.
     */
    public int [] digital = new int[4];

}
