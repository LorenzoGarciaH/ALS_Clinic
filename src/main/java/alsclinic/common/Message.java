package alsclinic.common;

import com.google.gson.JsonObject;

/**
 * Defines the protocol message types and response statuses and provides factory methods for JSON messages.
 */
public class Message {
    /**
     * Message type for starting a session.
     */
    public static final String START_SESSION="START_SESSION";
    /**
     * Message type for ending a session.
     */
    public static final String END_SESSION="END_SESSION";
    /**
     * Message type for sending a patient report.
     */
    public static final String PATIENT_REPORT="PATIENT_REPORT";
    /**
     * Message type for sending a measurement.
     */
    public static final String MEASUREMENT="MEASUREMENT";
    public static final String CHECK_PATIENT_ID = "CHECK_PATIENT_ID";
    /**
     * Request type for listing patients.
     */

    public static final String GET_PATIENTS="GET_PATIENTS";
    /**
     * Request type for listing a patient's sessions.
     */
    public static final String GET_SESSIONS="GET_SESSIONS";
    /**
     * Request type for retrieving a session's history.
     */
    public static final String GET_HISTORY="GET_HISTORY";
    /**
     * Request type for adding a clinical annotation to a session.
     */
    public static final String ADD_ANNOTATION="ADD_ANNOTATION";

    /**
     * Response status indicating success.
     */
    public static final String OK="OK";
    /**
     * Response status indicating an error.
     */
    public static final String ERROR="ERROR";

    private Message(){

    }
    /**
     * Creates a JSON message with a {@code type} field.
     *
     * @param type message type
     * @return a new JSON object with the specified fields
     */
    public static JsonObject create(String type){
        JsonObject message=new JsonObject();
        message.addProperty("type", type);
        return message;
    }
    /**
     * Creates a JSON message with the fields {@code type} and {@code patientId}.
     *
     * @param type message type
     * @param patientId patient identifier
     * @return a new JSON object with the specified fields
     */
    public static JsonObject create(String type,String patientId){
        JsonObject message= create(type);
        message.addProperty("patientId", patientId);
        return message;
    }
    /**
     * Creates a JSON message with the fields {@code type}, {@code patientId}, and {@code sessionId}.
     *
     * @param type message type
     * @param patientId patient identifier
     * @param sessionId session identifier
     * @return a new JSON object with the specified fields
     */
    public static JsonObject create(String type,String patientId,String sessionId){
        JsonObject message= create(type,patientId);
        message.addProperty("sessionId", sessionId);
        return message;
    }
}
