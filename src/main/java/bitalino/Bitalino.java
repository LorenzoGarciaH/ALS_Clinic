
/**
 \mainpage

 The %Bitalino Java API (available at http://www.bitalino.com/API/API_Java.zip) is a BlueCove-powered library which enables Java applications to communicate with a %Bitalino device through a simple interface.
 The API is composed of implementation files (Bitalino.java and Frame.java), a set of auxiliary files to handle errors and exception (BITalinoErrorTypes.java and BITalinoException.java), and an auxiliary file for device discovery (DeviceDiscoverer.java).
 A sample test application in Java (test.java()) is also provided.

 This code base has been designed to enable direct Bluetooth connection using the device Bluetooth MAC address (Windows and Mac OS);

 The API exposes the class Bitalino, and each instance of this class represents a connection to a %Bitalino device. The connection is established with the Bitalino.open(...) method and released with the Bitalino.close() method.

 \section sampleapp About the sample application

 The sample application (test.java) creates an instance to a %Bitalino device.
 Then it opens the connection, starts acquiring channels 1 and 5 on the device at 1000 Hz, reads 300 samples and toggles the digital outputs (green LED should turn on). Afterwards, the acquisition is stopped and the connection closed.

 The Bitalino.open() method must be used to connect to the device.
 The string passed to the constructor should be a Bluetooth MAC address including the ':' delimiter (to use the sample application you must change the MAC address therein).

 \section configuration Configuring the IDE

 To use the library and sample application:
 - launch your IDE;
 - make sure that you have the Eclipse Integration Plugin installed (if you haven't, go to "File > Settings > Plugins > Install JetBrains Plugin…" and install the plugin);
 - to import the Java API project go to "File > New… > From Existing Sources…", then select your project folder in the dialog window, choose the .project file and press "OK";
 - make sure that the “Select Eclipse projects directory:” field is the actual path of your project folder and then press "Next";
 - if unselected, select the project “API_BITalino” in order to import it and press "Next";
 - select your project SDK and press "Finish";
 - as the file .userlibraries is not available in the project, when the IDE asks for it just press "Cancel";
 - now that the project has been successfully imported, go to "File > Project Structure…", under "Project Settings", select "Modules" and click on API_BITALINO;
 - at this point, in the "Dependencies" tab, make sure that the Module SDK is the same that you choose to your project;
 - then remove the “Referenced Libraries” by selecting and pressing the minus icon on the left of the window;
 - press "Apply" and then "OK" in the bottom of the dialog;
 - under the API_BITALINO folder, select the "src" folder.
 - click on the test.java file with the right button of your mouse and select the “Run ‘test.main()’”.

 */

package bitalino;

import javax.bluetooth.RemoteDevice;
import javax.microedition.io.Connector;
import javax.microedition.io.StreamConnection;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Vector;

/**
 * Bluetooth client for configuring a BITalino device and reading acquisition frames.
 */
public class Bitalino {
    /// Array with the list of analog inputs to be acquired from the device (auxiliary variable)
    private int[] analogChannels = null;

    /// Number of bytes expected for a frame sent by the device (auxiliary variable)
    private int number_bytes = 0;

    /// Instance of the Bluetooth socket connection established with the Bitalino device
    private StreamConnection hSocket = null;

    /// Instance of the data stream with data coming from the Bitalino device
    private DataInputStream iStream = null;

    /// Instance of the data stream through which data can be sent to the Bitalino device
    private DataOutputStream oStream = null;
    private volatile boolean acquiring = false;


    /**
     * Creates a BITalino client with no device connection.
     */
    public Bitalino() {}

    /**
     * Checks the standard BITalino sampling rates.
     *
     * @param samplingRate sampling frequency in hertz
     * @return {@code true} for 1, 10, 100, or 1000 Hz
     */
    public static boolean isSuportedSamplingRate(int samplingRate){
        return samplingRate==1||samplingRate==10||samplingRate==100||samplingRate==1000;
    }

    /**
     * Searches for nearby Bluetooth devices named BITalino.
     *
     * @return discovered BITalino devices
     * @throws InterruptedException if the waiting thread is interrupted
     */
    public Vector<RemoteDevice> findDevices() throws InterruptedException
    {
        DeviceDiscoverer finder = new  DeviceDiscoverer();
        while (finder.inqStatus == null)
        {
            Thread.sleep(1000);
        }
        finder.inqStatus = null;
        return finder.remoteDevices;

    }
    /**
     * Reports whether the connection and both streams are initialized.
     *
     * @return {@code true} if all connection resources are present
     */
    public boolean isOpen()
    {
        return hSocket != null && iStream != null && oStream != null;
    }

    /**
     * Reports the local acquisition state.
     *
     * @return {@code true} if acquisition is active
     */
    public boolean isAcquiring()
    {
        return acquiring;
    }

    /**
     * Sampling rates supported by the device, in hertz.
     */
    public static final int[] SUPPORTED_SAMPLING_RATES = {1, 10, 100, 1000};

    /**
     * Checks whether a rate occurs in {@link #SUPPORTED_SAMPLING_RATES}.
     *
     * @param samplingRate sampling frequency in hertz
     * @return {@code true} if the rate is in the array
     */
    public static boolean isSupportedSamplingRate(int samplingRate)
    {
        for (int r : SUPPORTED_SAMPLING_RATES)
        {
            if (r == samplingRate) return true;
        }
        return false;
    }


    /**
     * Connects to a device at 1000 Hz.
     *
     * @param macAdd Bluetooth MAC address, with or without colon separators
     * @throws BITalinoException if the address is invalid or the connection cannot be opened or configured
     */
    public void open(String macAdd) throws Throwable
    {
        open(macAdd, 1000);
    }

    /**
     * Connects to a device and sets its sampling rate.
     *
     * @param macAdd Bluetooth MAC address, with or without colon separators
     * @param samplingRate sampling frequency in hertz (1, 10, 100, or 1000)
     * @throws BITalinoException if the address or rate is invalid, or the connection fails
     */
    public void open(String macAdd, int samplingRate) throws BITalinoException
    {
        if (macAdd.split(":").length > 1)
        {
            macAdd = macAdd.replace(":", "");
        }
        if (macAdd.length() != 12)
        {
            throw new BITalinoException(BITalinoErrorTypes.MACADDRESS_NOT_VALID);
        }

        try
        {
            hSocket = (StreamConnection) Connector.open("btspp://" + macAdd + ":1", Connector.READ_WRITE);
            iStream = hSocket.openDataInputStream();
            oStream = hSocket.openDataOutputStream();
            Thread.sleep(2000);

        }
        catch (Exception e)
        {
            closeQuietly();
            throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED, e);
        }

        try
        {
            int variableToSend = 0;
            // Configure sampling rate

            switch(samplingRate)
            {
                case 1000:
                    variableToSend = 0x3;
                    break;
                case 100:
                    variableToSend = 0x2;
                    break;
                case 10:
                    variableToSend = 0x1;
                    break;
                case 1:
                    variableToSend = 0x0;
                    break;
                default:
                    throw new BITalinoException(BITalinoErrorTypes.SAMPLING_RATE_NOT_DEFINED);
            }
            variableToSend = (variableToSend<<6)|0x03;
            Write(variableToSend);
        }
        catch (BITalinoException e)
        {
            closeQuietly();
            throw e;
        }
    }

    /**
     * Starts acquisition and stores values in each frame in ascending input order.
     *
     * @param anChannels distinct zero-based analog inputs (0 through 5 for A1 through A6)
     * @throws BITalinoException if the input list is invalid, the device is disconnected,
     *         acquisition is already active, or the start command fails
     */
    public void start(int[] anChannels) throws BITalinoException
    {
        if (!isOpen())
        {
            throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED);
        }
        if (acquiring)
        {
            throw new BITalinoException(BITalinoErrorTypes.DEVICE_NOT_IDLE);
        }
        if (anChannels == null || anChannels.length == 0 || anChannels.length > 6)
        {
            throw new BITalinoException(BITalinoErrorTypes.ANALOG_CHANNELS_NOT_VALID);
        }

        int[] sorted = anChannels.clone();
        Arrays.sort(sorted);
        int bit = 1;
        for (int k = 0; k < sorted.length; k++)
        {
            int i = sorted[k];
            if (i < 0 || i > 5 || (k > 0 && sorted[k - 1] == i))
            {
                throw new BITalinoException(BITalinoErrorTypes.ANALOG_CHANNELS_NOT_VALID);
            }
            bit = bit | 1 << (2 + i);
        }

        int nChannels = sorted.length;
        if (nChannels <= 4)
        {
            number_bytes = (int) Math.ceil(((float) 12 + (float) 10 * nChannels) / 8);
        }
        else
        {
            number_bytes = (int) Math.ceil(((float) 52 + (float) 6 * (nChannels - 4)) / 8);
        }

        analogChannels = sorted;
        try
        {
            Write(bit);
        }
        catch (BITalinoException e)
        {
            throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED, e);
        }
        acquiring = true;
    }
    /**
     * Stops an active acquisition. If acquisition is idle, this method returns immediately.
     *
     * @throws BITalinoException if the stop command cannot be sent
     */
    public void stop() throws BITalinoException
    {
        if (!acquiring)
        {
            return;
        }
        acquiring = false;
        try
        {
            Write(0);
        }
        catch (BITalinoException e)
        {
            throw new BITalinoException(BITalinoErrorTypes.BT_DEVICE_NOT_CONNECTED, e);
        }
    }

    /**
     * Attempts to stop any active acquisition and releases the Bluetooth resources.
     * This method can be called repeatedly, including before a connection is opened.
     *
     * @throws BITalinoException retained in the method signature for compatibility
     */
    public void close() throws BITalinoException
    {
        if (acquiring && oStream != null)
        {
            try
            {
                stop();
            }
            catch (BITalinoException ignored)
            {
                // the link is probably already gone; keep closing
            }
        }
        closeQuietly();
    }
    private void closeQuietly()
    {
        acquiring = false;
        try { if (iStream != null) iStream.close(); } catch (IOException ignored) { }
        try { if (oStream != null) oStream.close(); } catch (IOException ignored) { }
        try { if (hSocket != null) hSocket.close(); } catch (IOException ignored) { }
        iStream = null;
        oStream = null;
        hSocket = null;
    }

    /**
     * Sends one command byte to the connected device and pauses briefly.
     *
     * @param data command value, whose low eight bits are sent
     * @throws BITalinoException if the command cannot be sent or the wait is interrupted
     */
    public void Write(int data) throws BITalinoException
    {
        try
        {
            oStream.write(data);
            oStream.flush();
            Thread.sleep(1000);
        }
        catch (Exception e)
        {
            throw new BITalinoException(BITalinoErrorTypes.LOST_COMMUNICATION);
        }
    }


    private Frame[] decode(byte[] buffer) throws IOException, BITalinoException
    {
        /** Unpack a raw byte stream into a frames vector.
         * \param[in] buffer Vector with the bytes read from the device.
         * \return Vector of frames decoded frames.
         * \exception BITalinoException (BITalinoErrorTypes.INCORRECT_DECODE)
         */
        try
        {
            Frame[] frames = new Frame[1];
            int j=(number_bytes-1), i=0, CRC = 0,x0=0,x1=0,x2=0,x3=0,out=0,inp=0;
            CRC= (buffer[j-0]&0x0F)&0xFF;
            // check CRC
            for (int bytes = 0; bytes<number_bytes;bytes++)
            {
                for (int bit=7;bit>-1;bit--)
                {
                    inp=(buffer[bytes])>>bit & 0x01;
                    if (bytes == (number_bytes - 1) && bit<4)
                    {
                        inp = 0;
                    }
                    out=x3;
                    x3=x2;
                    x2=x1;
                    x1=out^x0;
                    x0=inp^out;
                }
            }
            //if the message was correctly received, it starts decoding
            if (CRC == ((x3<<3)|(x2<<2)|(x1<<1)|x0))
            {

                /*parse frames*/

                frames[i]=new Frame();
                frames[i].seq = (short) ((buffer[j-0]&0xF0)>>4)&0xf;
                frames[i].digital[0] = (short)((buffer[j-1]>>7)&0x01);
                frames[i].digital[1] = (short)((buffer[j-1]>>6)&0x01);
                frames[i].digital[2] = (short)((buffer[j-1]>>5)&0x01);
                frames[i].digital[3] = (short)((buffer[j-1]>>4)&0x01);

                /*parse buffer frame*/
                switch(analogChannels.length-1)
                {

                    case 5:
                        frames[i].analog[5]= (short)((buffer[j-7]&0x3F));
                    case 4:

                        frames[i].analog[4] = (short)((((buffer[j-6]&0x0F)<<2)|((buffer[j-7]&0xc0)>>6))&0x3f);
                    case 3:

                        frames[i].analog[3] = (short)((((buffer[j-5]&0x3F)<<4)|((buffer[j-6]&0xf0)>>4))&0x3ff);
                    case 2:

                        frames[i].analog[2] = (short)((((buffer[j-4]&0xff)<<2)|(((buffer[j-5]&0xc0)>>6)))&0x3ff);
                    case 1:

                        frames[i].analog[1] = (short)((((buffer[j-2]&0x3)<<8)|(buffer[j-3])&0xff)&0x3ff);
                    case 0:

                        frames[i].analog[0] = (short)((((buffer[j-1]&0xF)<<6)|((buffer[j-2]&0XFC)>>2))&0x3ff);
                }


            }
            else
            {
                frames[i]=new Frame();
                frames[i].seq = -1;
            }
            return frames;
        }
        catch (Exception e)
        {
            throw new BITalinoException(BITalinoErrorTypes.INCORRECT_DECODE);
        }
    }

    /**
     * Reads the requested number of frames from the device during an active acquisition.
     * This method blocks while waiting for bytes from the device.
     *
     * @param nSamples number of frames to read
     * @return array containing the requested frames in acquisition order
     * @throws BITalinoException if reading or decoding fails
     */
    public Frame[] read(int nSamples) throws BITalinoException
    {
        try
        {
            Frame[] frames = new Frame[nSamples];
            byte[] buffer = new byte[number_bytes];
            byte[] bTemp = new byte[1];
            int i=0;
            while (i<nSamples)
            {
                iStream.readFully(buffer,0,number_bytes);
                Frame[] f = decode(buffer);
                if (f[0].seq == -1)
                {
                    while (f[0].seq == -1)
                    {
                        iStream.readFully(bTemp,0,1);
                        for (int j = number_bytes-2; j >= 0; j--)
                        {
                            buffer[j+1] = buffer[j];
                        }
                        buffer[0] = bTemp[0];
                        f = decode(buffer);
                    }
                    frames[i] = f[0];
                }
                else
                {

                    frames[i] = f[0];
                }
                i++;
            }
            return frames;
        }
        catch (Exception e)
        {
            throw new BITalinoException (BITalinoErrorTypes.LOST_COMMUNICATION);
        }

    }
}
