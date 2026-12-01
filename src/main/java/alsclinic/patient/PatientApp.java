package alsclinic.patient;

import java.io.*;
import java.util.Scanner;
import java.util.UUID;


/**
 * Console entry point for submitting a patient monitoring session.
 */
public class PatientApp {

    /**
     * Prompts for a patient ID and symptoms, creates a session ID, and submits the session.
     *
     * @param args command-line arguments, which this application ignores
     */
    public static void main(String[] args) {
        Scanner console = new Scanner(System.in);

        PatientClinic clinic = new PatientClinic();

        String patientId;

        try {
            patientId = requestPatientId(console, clinic);
        } catch (IOException e) {
            System.err.println("Could not check patient ID: " + e.getMessage());
            return;
        }

        System.out.print("Symptoms: ");
        String symptoms = console.nextLine().trim();

        if (symptoms.isEmpty()) {
            System.out.println("Enter a symptom report or type 'No symptoms'.");
            return;
        }

        String sessionId = UUID.randomUUID().toString();
        System.out.println("Session ID: " + sessionId);

        try {
            clinic.submitSession(patientId, sessionId, symptoms);
            System.out.println("Session submitted successfully.");
        } catch (IOException e) {
            System.err.println("Could not submit session: " + e.getMessage());
        }
    }
    private static String requestPatientId(
            Scanner scanner, PatientClinic clinic) throws IOException {

        while (true) {

            System.out.print("Patient ID: ");
            String patientId = scanner.nextLine().trim();

            if (!patientId.matches("[A-Za-z0-9_-]{1,64}")) {
                System.out.println("Invalid patient ID.");
                continue;
            }

            if (!clinic.checkPatientId(patientId)) {
                return patientId;
            }

            System.out.println("This patient ID already exists.");

            while (true) {

                System.out.print(
                        "Have you had a previous session? (yes/no): ");

                String answer = scanner.nextLine().trim();

                if (answer.equalsIgnoreCase("yes")) {
                    System.out.println("Welcome back.");
                    return patientId;
                }

                if (answer.equalsIgnoreCase("no")) {
                    System.out.println("This patient ID is already in use.");
                    System.out.println("Please enter a different patient ID.");
                    break;
                }

                System.out.println("Please answer yes or no.");
            }
        }
    }
}
