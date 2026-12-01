package alsclinic.doctor;

import java.io.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import alsclinic.common.Message;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * TCP client for retrieving clinical data and sending annotations to the
 * hospital server. Requests and responses are UTF-8 JSON objects, with
 * one object per line and one response per request.
 */
public class DoctorClient implements AutoCloseable{
    private final Socket socket;
    private final BufferedReader reader;
    private final PrintWriter writer;
    /**
     * Connects to the server and sets a five-second timeout for socket reads.
     *
     * @param host server hostname or address
     * @param port server TCP port
     * @throws Exception if the connection cannot be opened or configured
     */
    public DoctorClient(String host, int port) throws Exception {
        socket = new Socket(host, port);
        socket.setSoTimeout(5000);
        reader=new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        writer=new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
    }
    /**
     * Sends a JSON request and reads one line of response.
     *
     * @param request JSON object to send to the server
     * @return the JSON object returned by the server
     * @throws IOException if sending or reading fails, the read times out, the
     *         server closes the connection, or the response is not a valid JSON object
     */
    public JsonObject sendRequest(JsonObject request) throws IOException {
        writer.println(request.toString());
        if (writer.checkError()) {
            throw new IOException("Error sending request to server.");
        }
        String responseLine = reader.readLine();
        if (responseLine == null) {
            throw new IOException("Server closed the connection unexpectedly.");
        }
        try {
            return JsonParser.parseString(responseLine).getAsJsonObject();
        } catch (Exception e) {
            throw new IOException("Invalid JSON response from server: " + responseLine, e);
        }
    }
    /**
     * Requests the list of patients registered on the server.
     *
     * @return the JSON response, which contains {@code patients} on success
     * @throws IOException if the request or response exchange fails
     */
    public JsonObject getPatients()throws IOException{
        return sendRequest(Message.create(Message.GET_PATIENTS));
    }
    /**
     * Requests the list of sessions for a patient.
     *
     * @param patientId patient identifier
     * @return the JSON response, which contains {@code sessions} on success
     * @throws IOException if the request or response exchange fails
     */
    public JsonObject getSessions(String patientId)throws IOException{
        return sendRequest(Message.create(Message.GET_SESSIONS,patientId));
    }
    /**
     * Requests the history and clinical annotations for a session.
     *
     * @param patientId patient identifier
     * @param sessionId session identifier
     * @return the JSON response, which contains {@code history} and
     *         {@code annotations} on success
     * @throws IOException if the request or response exchange fails
     */
    public JsonObject getHistory(String patientId, String sessionId)throws IOException{
        return sendRequest(Message.create(Message.GET_HISTORY,patientId,sessionId));
    }
    /**
     * Asks the server to save a clinical annotation for a session.
     *
     * @param patientId patient identifier
     * @param sessionId session identifier
     * @param comment annotation text
     * @return the JSON response containing the operation status
     * @throws IOException if the request or response exchange fails
     */
    public JsonObject addAnnotation(String patientId, String sessionId, String comment)throws IOException{
        JsonObject request=Message.create(Message.ADD_ANNOTATION,patientId,sessionId);
        request.addProperty("comment",comment);
        return sendRequest(request);
    }
    /**
     * Closes the socket and its associated input and output streams.
     *
     * @throws IOException if an error occurs while closing the socket
     */
    @Override
    public void close() throws IOException {
        socket.close();
    }
}
