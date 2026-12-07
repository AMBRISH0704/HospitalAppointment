package com.hospital.model;

/**
 * Represents a scheduled or cancelled hospital appointment.
 */
public class Appointment {
    public static final String STATUS_BOOKED = "BOOKED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private final String appointmentId;
    private final String patientId;
    private final String doctorId;
    private final String date;
    private final String time;
    private String status;

    public Appointment(String appointmentId, String patientId, String doctorId,
                       String date, String time, String status) {
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.date = date;
        this.time = time;
        this.status = status;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getDoctorId() {
        return doctorId;
    }

    public String getDate() {
        return date;
    }

    public String getTime() {
        return time;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isBooked() {
        return STATUS_BOOKED.equalsIgnoreCase(status);
    }

    public String toRecordLine() {
        return String.join("|", appointmentId, patientId, doctorId, date, time, status);
    }

    public static Appointment fromRecordLine(String line) {
        String[] parts = line.split("\\|", -1);
        if (parts.length < 6) {
            throw new IllegalArgumentException("Invalid appointment record: " + line);
        }
        return new Appointment(
                parts[0].trim(),
                parts[1].trim(),
                parts[2].trim(),
                parts[3].trim(),
                parts[4].trim(),
                parts[5].trim()
        );
    }
}
