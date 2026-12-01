package alsclinic.patient;

import alsclinic.common.Message;
import bitalino.BITalinoException;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Sends patient monitoring sessions to the hospital server.
 */
public class PatientClinic {
    private static final int REPLY_TIMEOUT_MS = 5000;
    private static final int SAMPLING_RATE_HZ = 1000;
    private static final Duration RECORDING_DURATION = Duration.ofSeconds(15);
    private static final Gson GSON = new Gson();

    /**
     * Starts a session, sends the symptom report and measurements, and ends the session.
     * The {@code als.server.host} and {@code als.server.port} system properties
     * select the server and default to {@code localhost} and {@code 9000}.
     * Set {@code als.bitalino.address} to capture signals from a BITalino device.
     * A blank address sends built-in sample data.
     *
     * @param patientId patient identifier
     * @param sessionId monitoring session identifier
     * @param symptoms patient-reported symptoms
     * @throws IOException if acquisition or communication fails, or the server rejects a message
     */
    public void submitSession(String patientId, String sessionId, String symptoms)
            throws IOException {
        String serverHost = System.getProperty("als.server.host", "localhost");
        int serverPort = Integer.getInteger("als.server.port", 9000);
        String bluetoothAddress = System.getProperty("als.bitalino.address", "").trim();

        try (Socket socket = new Socket(serverHost, serverPort)) {
            socket.setSoTimeout(REPLY_TIMEOUT_MS);

            PrintWriter output = new PrintWriter(
                    socket.getOutputStream(), true, StandardCharsets.UTF_8);
            BufferedReader input = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            JsonObject start = createMessage("START_SESSION", patientId, sessionId);
            start.addProperty("startedAt", Instant.now().toString());
            sendAndRequireOk(start, output, input);

            SymptomReport symptomReport = new SymptomReport(symptoms, Instant.now());
            JsonObject report = createMessage("PATIENT_REPORT", patientId, sessionId);
            report.addProperty("symptoms", symptomReport.symptoms());
            report.addProperty("submittedAt", symptomReport.submittedAt().toString());
            sendAndRequireOk(report, output, input);

            if (bluetoothAddress.isBlank()) {
                sendSimulatedMeasurements(patientId, sessionId, output, input);
            } else {
                recordAndSend(bluetoothAddress, patientId, sessionId, output, input);
            }

            JsonObject end = createMessage("END_SESSION", patientId, sessionId);
            end.addProperty("endedAt", Instant.now().toString());
            sendAndRequireOk(end, output, input);
        }
    }

    private static void sendSimulatedMeasurements(
            String patientId, String sessionId, PrintWriter output, BufferedReader input)
            throws IOException {
        Instant firstSampleAt = Instant.now();

        JsonObject ecg = measurementMessage(
                patientId, sessionId, "ECG", "A2", SAMPLING_RATE_HZ,
                firstSampleAt, true, new int[]{512, 514, 511});
        sendAndRequireOk(ecg, output, input);

        JsonObject emg = measurementMessage(
                patientId, sessionId, "EMG", "A1", SAMPLING_RATE_HZ,
                firstSampleAt, true, new int[]{500, 530, 502});
        sendAndRequireOk(emg, output, input);
    }

    private static void recordAndSend(
            String bluetoothAddress, String patientId, String sessionId,
            PrintWriter output, BufferedReader input) throws IOException {
        List<AcquisitionChannel> channels = List.of(
                AcquisitionChannel.of(SensorType.ECG),
                AcquisitionChannel.of(SensorType.EMG));

        try (BitalinoManager source = new BitalinoManager(
                bluetoothAddress, SAMPLING_RATE_HZ, channels)) {
            AcquisitionRecorder.Result result = new AcquisitionRecorder().record(
                    source, RECORDING_DURATION, block -> {
                        for (AcquisitionChannel channel : channels) {
                            JsonObject message = measurementMessage(
                                    patientId,
                                    sessionId,
                                    channel.sensor().name(),
                                    channel.inputName(),
                                    source.getSamplingRateHz(),
                                    block.firstSampleTime(),
                                    false,
                                    block.rawOf(channel.sensor()));

                            message.addProperty("droppedFrames", block.droppedFrames());
                            sendAndRequireOk(message, output, input);
                        }
                    });

            if (!result.isSuccessful()) {
                Exception error = result.error();
                String detail = error == null ? "" : " - " + error.getMessage();
                throw new IOException("Recording stopped: " + result.reason() + detail, error);
            }
        } catch (BITalinoException e) {
            throw new IOException("Could not open BITalino: " + e.getMessage(), e);
        }
    }

    private static JsonObject measurementMessage(
            String patientId, String sessionId, String signalType,
            String channel, int samplingRateHz, Instant firstSampleAt,
            boolean simulated, int[] samples) {
        JsonObject message = createMessage("MEASUREMENT", patientId, sessionId);
        message.addProperty("signalType", signalType);
        message.addProperty("channel", channel);
        message.addProperty("samplingRateHz", samplingRateHz);
        message.addProperty("unit", "ADC_COUNTS");
        message.addProperty("firstSampleAt", firstSampleAt.toString());
        message.addProperty("simulated", simulated);
        message.add("samples", GSON.toJsonTree(samples));
        return message;
    }

    private static void sendAndRequireOk(
            JsonObject message, PrintWriter output, BufferedReader input)
            throws IOException {
        String type = message.get("type").getAsString();

        output.println(message);
        if (output.checkError()) {
            throw new IOException(type + ": could not send message");
        }

        String reply;
        try {
            reply = input.readLine();
        } catch (IOException e) {
            throw new IOException(
                    type + ": could not read server reply: " + e.getMessage(), e);
        }

        if (reply == null) {
            throw new IOException(type + ": server closed the connection without replying");
        }

        if (!"OK".equals(reply)) {
            throw new IOException(type + ": " + reply);
        }
    }

    private static JsonObject createMessage(
            String type, String patientId, String sessionId) {
        JsonObject message = new JsonObject();
        message.addProperty("type", type);
        message.addProperty("patientId", patientId);
        message.addProperty("sessionId", sessionId);
        return message;
    }
    public boolean checkPatientId(String patientId) throws IOException {

        String host = System.getProperty("als.server.host", "localhost");
        int port = Integer.getInteger("als.server.port", 9000);

        try (Socket socket = new Socket(host, port);
             BufferedReader input = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(),
                             StandardCharsets.UTF_8));
             PrintWriter output = new PrintWriter(
                     new OutputStreamWriter(socket.getOutputStream(),
                             StandardCharsets.UTF_8), true)) {

            socket.setSoTimeout(5000);

            JsonObject request = new JsonObject();
            request.addProperty("type",  Message.CHECK_PATIENT_ID);
            request.addProperty("patientId", patientId);

            output.println(request.toString());

            if (output.checkError()) {
                throw new IOException("Could not send patient ID");
            }

            String reply = input.readLine();

            if (reply == null) {
                throw new IOException("Server did not respond");
            }

            try {
                JsonObject response = JsonParser.parseString(reply)
                        .getAsJsonObject();

                if (!"OK".equals(response.get("status").getAsString())) {
                    throw new IOException("Could not check patient ID");
                }

                if (!response.has("exists")
                        || !response.get("exists").isJsonPrimitive()
                        || !response.get("exists")
                        .getAsJsonPrimitive().isBoolean()) {
                    throw new IOException("Invalid server response");
                }

                return response.get("exists").getAsBoolean();

            } catch (RuntimeException e) {
                throw new IOException("Invalid server response", e);
            }
        }
    }
}
