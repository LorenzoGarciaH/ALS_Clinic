package alsclinic.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Accepts hospital client connections and dispatches each one to a worker
 * that shares the server's {@link DataStorage}.
 */
public class   HospitalServer {
    private final Set<Socket> clients = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private ServerSocket serverSocket;
    private final DataStorage storage;
    /**
     * Initializes the data store using the {@code als.data.dir} system
     * property. The default directory is {@code data}.
     *
     * @throws IOException if the data directory cannot be initialized
     */
    public HospitalServer()throws IOException{
        String dataDirectory = System.getProperty("als.data.dir", "data");
        storage = new DataStorage(dataDirectory);
    }
    /**
     * Starts the administrator console and accepts clients on the calling thread.
     * The {@code als.server.port} system property sets the listening port and
     * defaults to {@code 9000}. The accept loop runs until shutdown or a socket error.
     *
     * @throws IOException if the listening socket cannot be opened or accepting a client fails
     */
    public void start()throws IOException{
        int serverPort = Integer.getInteger("als.server.port", 9000);
        serverSocket = new ServerSocket(serverPort);
        System.out.println("Hospital server started on port " + serverPort);

        Thread adminThread= new Thread(new AdminConsole(this),"admin-console");
        adminThread.setDaemon(true);
        adminThread.start();
        while (running.get()){
            try {
                Socket client = serverSocket.accept();
                clients.add(client);
                if (!running.get()) {
                    clients.remove(client);
                    client.close();
                    break;
                }
                Thread worker = new Thread(()->{
                    try {
                        new ClientHandler(client,storage).run();
                    }
                    catch (Exception e){
                        System.out.println("Error handling client: "+e.getMessage());
                    }finally {
                        clients.remove(client);
                        System.out.println("Client disconnected. Total connected clients: "+clients.size());
                    }
                });
                worker.start();
                System.out.println("New client connected. Total connected clients: " + clients.size());
            }catch (SocketException e){
                if (running.get()){
                   throw e;
                }
            }
        }
    }
    /**
     * Reports the current number of tracked client connections.
     *
     * @return number of connected clients
     */
    public int getConnectedClients(){
        return clients.size();
    }
    /**
     * Requests shutdown and attempts to close the listening socket and all
     * tracked client sockets. Subsequent calls have no effect.
     */
    public void shutdown(){
        if (!running.compareAndSet(true,false)){
            return;
        }
        System.out.println("Shutting down server...");
        try {
            if (serverSocket!=null&&!serverSocket.isClosed()){
                serverSocket.close();
            }
        }catch (IOException e){
            System.out.println("Error shutting down server: "+e.getMessage());
        }
        for (Socket client:clients) {
            try {
                client.close();
            } catch (IOException e) {
                System.out.println("Error closing client socket: " + e.getMessage());
            }
        }
        System.out.println("Hospital server shutdown requested.");
    }
    /**
     * Creates and starts the server using its system property configuration.
     *
     * @param args command-line arguments, which this application ignores
     */
    public static void main(String[] args) {
       try {
              HospitalServer server = new HospitalServer();
              server.start();
       }catch (Exception e) {
           System.out.println("Server error: " + e.getMessage());

       }
    }
}
