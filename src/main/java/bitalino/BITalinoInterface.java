package bitalino;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Standalone example that connects to a BITalino device and prints acquired samples.
 */
public class BITalinoInterface {
    /**
     * Most recently acquired block of frames.
     */
    public static Frame[] frame;

    /**
     * Connects to the specified device and prints samples from analog inputs A2 and A6.
     *
     * @param args command-line arguments, with the device Bluetooth MAC address first
     */
    public static void main(String[] args) {
        if (args.length != 1 || !args[0].matches("(?i)([0-9a-f]{12}|[0-9a-f]{2}(:[0-9a-f]{2}){5})")) {
            System.err.println("Usage: BITalinoInterface <Bluetooth MAC address>");
            return;
        }

        Bitalino bitalino = null;
        try {
            bitalino = new Bitalino();
            String macAddress = args[0];
            int SamplingRate = 10;
            bitalino.open(macAddress, SamplingRate);

            // start acquisition on analog channels A2 and A6
            //If you want A1, A3 and A4 you should use {0,2,3}
            int[] channelsToAcquire = {1, 5};
            bitalino.start(channelsToAcquire);

            int blockSize = 10;
            int sampleCount = 10_000;
            for (int offset = 0; offset < sampleCount; offset += blockSize) {
                frame = bitalino.read(blockSize);

                System.out.println("size block: " + frame.length);

                //Print the samples
                for (int i = 0; i < frame.length; i++) {
                    System.out.println((offset + i) + " seq: " + frame[i].seq + " "
                                    + frame[i].analog[0] + " "
                                    + frame[i].analog[1] + " "
                            //  + frame[i].analog[2] + " "
                            //  + frame[i].analog[3] + " "
                            //  + frame[i].analog[4] + " "
                            //  + frame[i].analog[5]
                    );

                }
            }
            //stop acquisition
            bitalino.stop();
        } catch (BITalinoException ex) {
            Logger.getLogger(BITalinoInterface.class.getName()).log(Level.SEVERE, null, ex);
        } finally {
            try {
                //close bluetooth connection
                if (bitalino != null) {
                    bitalino.close();
                }
            } catch (BITalinoException ex) {
                Logger.getLogger(BITalinoInterface.class.getName()).log(Level.SEVERE, null, ex);
            }
        }

    }
}
