package bitalino;


import javax.bluetooth.*;
import java.util.Vector;

/**
 * Discovers nearby Bluetooth devices and collects those named BITalino.
 */
public class DeviceDiscoverer implements DiscoveryListener {


    /**
     * Discovered devices whose friendly name matches {@code bitalino}, ignoring case.
     */
    public Vector<RemoteDevice> remoteDevices = new Vector<RemoteDevice>();
    DiscoveryAgent discoveryAgent;
    /**
     * Most recently resolved friendly name.
     */
    public String deviceName;
    String inqStatus = null;

    /**
     * Starts a general Bluetooth inquiry. Setup failures are printed to the console.
     */
    public DeviceDiscoverer() {
        try {
            LocalDevice localDevice = LocalDevice.getLocalDevice();
            System.err.println(LocalDevice.getLocalDevice());
            discoveryAgent = localDevice.getDiscoveryAgent();
            discoveryAgent.startInquiry(DiscoveryAgent.GIAC, this);

        } catch(Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Resolves the discovered device name and adds matching devices to the results.
     *
     * @param remoteDevice discovered Bluetooth device
     * @param cod Bluetooth device class reported by the inquiry
     */
    public void deviceDiscovered(RemoteDevice remoteDevice, DeviceClass cod) {

        try
        {
            deviceName=remoteDevice.getFriendlyName(false); //Records devices names
            if (deviceName.equalsIgnoreCase("bitalino"))
            {
                remoteDevices.addElement(remoteDevice);
            }

        }
        catch(Exception e)
        {
            e.printStackTrace();
        }
    }

    /**
     * Records the result of the Bluetooth inquiry.
     *
     * @param discType inquiry completion status from the Bluetooth stack
     */
    public void inquiryCompleted(int discType)
    {

        if (discType == DiscoveryListener.INQUIRY_COMPLETED)
        {
            inqStatus = "Scan completed.";
        }
        else if (discType == DiscoveryListener.INQUIRY_TERMINATED)
        {
            inqStatus = "Scan terminated.";
        }
        else if (discType == DiscoveryListener.INQUIRY_ERROR)
        {
            inqStatus = "Scan with errors.";
        }
    }

    /**
     * Ignores service discovery results because this listener only performs device inquiry.
     *
     * @param transID service search transaction identifier
     * @param servRecord discovered service records
     */
    public void servicesDiscovered(int transID, ServiceRecord[] servRecord){}

    /**
     * Ignores service search completion because this listener only performs device inquiry.
     *
     * @param transID service search transaction identifier
     * @param respCode service search result code
     */
    public void serviceSearchCompleted(int transID, int respCode) {}
}
