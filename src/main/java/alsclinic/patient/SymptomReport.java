package alsclinic.patient;

import java.time.Instant;

/**
 * A symptom report submitted by a patient.
 *
 * @param symptoms patient-reported symptoms
 * @param submittedAt time the report was submitted
 */
public record SymptomReport(String symptoms, Instant submittedAt) {
}
