package com.hospital.storage;

import com.hospital.model.Appointment;
import com.hospital.model.Doctor;
import com.hospital.model.Patient;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages permanent plain-text file storage for doctors, patients, and appointments.
 */
public class FileStorageManager {
    private static final String DOCTORS_FILE = "doctors.txt";
    private static final String PATIENTS_FILE = "patients.txt";
    private static final String APPOINTMENTS_FILE = "appointments.txt";

    private final Path dataDir;
    private final Path doctorsPath;
    private final Path patientsPath;
    private final Path appointmentsPath;

    public FileStorageManager(Path dataDir) {
        this.dataDir = dataDir;
        this.doctorsPath = dataDir.resolve(DOCTORS_FILE);
        this.patientsPath = dataDir.resolve(PATIENTS_FILE);
        this.appointmentsPath = dataDir.resolve(APPOINTMENTS_FILE);
    }

    public synchronized void initialize() throws IOException {
        Files.createDirectories(dataDir);
        if (!Files.exists(doctorsPath) || Files.size(doctorsPath) == 0) {
            seedDefaultDoctors();
        }
        if (!Files.exists(patientsPath)) {
            Files.createFile(patientsPath);
        }
        if (!Files.exists(appointmentsPath)) {
            Files.createFile(appointmentsPath);
        }
    }

    private void seedDefaultDoctors() throws IOException {
        List<Doctor> defaults = new ArrayList<>();
        defaults.add(new Doctor("D101", "Dr. Arun", "Cardiologist", "MD, DM (Cardiology)", "Mon - Sat", "Room 101"));
        defaults.add(new Doctor("D102", "Dr. Priya", "Dermatologist", "MD (Dermatology)", "Mon - Sat", "Room 102"));
        defaults.add(new Doctor("D103", "Dr. Rahul", "Neurologist", "MD, DM (Neurology)", "Mon - Sat", "Room 201"));
        defaults.add(new Doctor("D104", "Dr. Sneha", "General Physician", "MBBS, MD (General Medicine)", "Mon - Sat", "Room 104"));

        List<String> lines = new ArrayList<>();
        for (Doctor doctor : defaults) {
            lines.add(doctor.toRecordLine());
        }
        writeLinesAtomically(doctorsPath, lines);
    }

    public synchronized Map<String, Doctor> loadDoctors() throws IOException {
        Map<String, Doctor> doctors = new LinkedHashMap<>();
        if (!Files.exists(doctorsPath)) {
            return doctors;
        }
        try (BufferedReader reader = Files.newBufferedReader(doctorsPath, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                Doctor doctor = Doctor.fromRecordLine(trimmed);
                doctors.put(doctor.getDoctorId().toUpperCase(), doctor);
            }
        }
        return doctors;
    }

    public synchronized Map<String, Patient> loadPatients() throws IOException {
        Map<String, Patient> patients = new LinkedHashMap<>();
        if (!Files.exists(patientsPath)) {
            return patients;
        }
        try (BufferedReader reader = Files.newBufferedReader(patientsPath, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                try {
                    Patient patient = Patient.fromRecordLine(trimmed);
                    patients.put(patient.getPatientId().toUpperCase(), patient);
                } catch (IllegalArgumentException e) {
                    System.err.println("[Storage Warning] Skipping malformed patient record: " + e.getMessage());
                }
            }
        }
        return patients;
    }

    public synchronized Map<String, Appointment> loadAppointments() throws IOException {
        Map<String, Appointment> appointments = new LinkedHashMap<>();
        if (!Files.exists(appointmentsPath)) {
            return appointments;
        }
        try (BufferedReader reader = Files.newBufferedReader(appointmentsPath, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                try {
                    Appointment appointment = Appointment.fromRecordLine(trimmed);
                    appointments.put(appointment.getAppointmentId().toUpperCase(), appointment);
                } catch (IllegalArgumentException e) {
                    System.err.println("[Storage Warning] Skipping malformed appointment record: " + e.getMessage());
                }
            }
        }
        return appointments;
    }

    public synchronized void savePatients(Map<String, Patient> patients) throws IOException {
        List<String> lines = new ArrayList<>(patients.size());
        for (Patient patient : patients.values()) {
            lines.add(patient.toRecordLine());
        }
        writeLinesAtomically(patientsPath, lines);
    }

    public synchronized void saveAppointments(Map<String, Appointment> appointments) throws IOException {
        List<String> lines = new ArrayList<>(appointments.size());
        for (Appointment appointment : appointments.values()) {
            lines.add(appointment.toRecordLine());
        }
        writeLinesAtomically(appointmentsPath, lines);
    }

    private void writeLinesAtomically(Path target, List<String> lines) throws IOException {
        Path tempFile = dataDir.resolve(target.getFileName().toString() + ".tmp");
        try (BufferedWriter writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }
        }
        Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
    }
}
