package alsclinic.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Stores patient session messages and clinical annotations in separate
 * JSON Lines files under each patient directory. Patient and session IDs
 * must contain 1 to 64 ASCII letters, digits, underscores, or hyphens.
 */
public class DataStorage {
    private static final Pattern VALID_ID= Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private final Path dataDirectory;
    /**
     * Initializes the data directory, creating it if needed.
     *
     * @param directory path to the root data directory
     * @throws IOException if the directory cannot be created or accessed
     */
    public DataStorage(String directory)throws IOException{
        dataDirectory= Path.of(directory);
        Files.createDirectories(dataDirectory);
    }
    /**
     * Appends a serialized message to the session log, creating it if needed.
     *
     * @param patientId patient identifier
     * @param sessionId session identifier
     * @param jsonMessage serialized JSON message to append as one line
     * @throws IllegalArgumentException if either identifier is invalid
     * @throws IOException if the directory or log cannot be created or written
     */
    public synchronized void save(String patientId, String sessionId, String jsonMessage)throws IOException{
        if(patientId==null||!VALID_ID.matcher(patientId).matches()||sessionId==null||!VALID_ID.matcher(sessionId).matches()){
            throw new IllegalArgumentException("Invalied patient or session ID");
        }

        Path patientDirectory= dataDirectory.resolve(patientId);
        Files.createDirectories(patientDirectory);
        Path file= patientDirectory.resolve(sessionId+".jsonl");
        Files.writeString(file,jsonMessage+System.lineSeparator(),StandardOpenOption.CREATE,StandardOpenOption.APPEND);
    }
    /**
     * Lists patient directories with valid identifiers.
     *
     * @return JSON array of patient identifiers
     * @throws IOException if the data directory cannot be listed
     */
    public synchronized JsonArray getPatients()throws IOException{
        JsonArray patients= new JsonArray();
        try (DirectoryStream<Path> directories= Files.newDirectoryStream(dataDirectory)) {
            for (Path entry:directories){
                if (Files.isDirectory(entry)&&VALID_ID.matcher(entry.getFileName().toString()).matches()){
                    patients.add(entry.getFileName().toString());
                }
            }
        }
        return patients;
    }
    /**
     * Lists the session log files for a patient.
     *
     * @param patientId patient identifier
     * @return JSON array of session identifiers, empty if the patient directory is absent
     * @throws IllegalArgumentException if the patient identifier is invalid
     * @throws IOException if the patient directory cannot be listed
     */
    public synchronized JsonArray getSessions(String patientId)throws IOException{
        validateId(patientId);
        JsonArray sessions=new JsonArray();
        Path patientDirectory= dataDirectory.resolve(patientId);
        if (!Files.exists(patientDirectory)||!Files.isDirectory(patientDirectory)) {
            return sessions;
        }
        try (Stream<Path> files= Files.list(patientDirectory)){
            files.filter(Files::isRegularFile).map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".jsonl")).forEach(name -> sessions.add(name.substring(0, name.length() - 6)));
        }
        return sessions;
    }
    /**
     * Reads the nonblank entries of a session log in file order.
     *
     * @param patientId patient identifier
     * @param sessionId session identifier
     * @return JSON array of recorded session messages
     * @throws IllegalArgumentException if either identifier is invalid or there is no regular session log file
     * @throws IOException if the session log cannot be read
     * @throws com.google.gson.JsonSyntaxException if a log entry cannot be parsed
     */
    public synchronized JsonArray getHistory(String patientId, String sessionId)throws IOException{
        validateId(patientId);
        validateId(sessionId);
        JsonArray history=new JsonArray();
        Path file= dataDirectory.resolve(patientId).resolve(sessionId+".jsonl");
        if (!Files.isRegularFile(file)){
            throw new IllegalArgumentException("Session file does not exist for patient: "+patientId+" and session: "+sessionId);
        }
        for (String line: Files.readAllLines(file, StandardCharsets.UTF_8)){
            if(!line.isBlank()){
                history.add(JsonParser.parseString(line));
            }
        }
        return history;
    }
    /**
     * Appends a timestamped clinical annotation for an existing session.
     *
     * @param patientId patient identifier
     * @param sessionId session identifier
     * @param comment annotation text
     * @throws IllegalArgumentException if an identifier is invalid, the comment is null or blank,
     *         or the session file is missing
     * @throws IOException if the annotation directory or log cannot be created or written
     */
    public synchronized void addAnnotation(String patientId, String sessionId, String comment)throws IOException {
        validateId(patientId);
        validateId(sessionId);
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("Comment cannot be null or blank");
        }
        Path patientDirectory= dataDirectory.resolve(patientId);
        Path sessionFile= patientDirectory.resolve(sessionId+".jsonl");
        if (!Files.exists(sessionFile)) {
            throw new IllegalArgumentException("Session file does not exist for patient: " + patientId + " and session: " + sessionId);
        }
        JsonObject annotation= new JsonObject();
        annotation.addProperty("type", "annotation");
        annotation.addProperty("comment", comment);
        annotation.addProperty("patientId", patientId);
        annotation.addProperty("sessionId", sessionId);
        annotation.addProperty("timestamp", Instant.now().toString());
        Path annotationsDirectory=patientDirectory.resolve("annotations");
        Files.createDirectories(annotationsDirectory);
        Path annotationFile=annotationsDirectory.resolve(sessionId+".jsonl");
        Files.writeString(annotationFile, annotation.toString() + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
    /**
     * Reads the nonblank entries of a session's annotation log in file order.
     *
     * @param patientId patient identifier
     * @param sessionId session identifier
     * @return JSON array of annotations, empty if the annotation file is absent
     * @throws IllegalArgumentException if either identifier is invalid
     * @throws IOException if the annotation log cannot be read
     * @throws com.google.gson.JsonSyntaxException if a log entry cannot be parsed
     */
    public synchronized JsonArray getAnnotations(String patientId, String sessionId)throws IOException {
        validateId(patientId);
        validateId(sessionId);
        JsonArray annotations= new JsonArray();
        Path file= dataDirectory.resolve(patientId).resolve("annotations").resolve(sessionId+".jsonl");
        if (!Files.exists(file)) {
            return annotations;
        }
        for (String line: Files.readAllLines(file, StandardCharsets.UTF_8)){
            if(!line.isBlank()){
                annotations.add(JsonParser.parseString(line));
            }
        }
        return annotations;
    }
    private void validateId(String id) {
        if (id == null || !VALID_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid ID: " + id);
        }
    }
    public synchronized boolean patientExists(String patientId) throws IOException {
        validateId(patientId);
        for (var patient : getPatients()) {
            if (patientId.equals(patient.getAsString())) {
                return true;
            }
        }
        return false;
    }
}
