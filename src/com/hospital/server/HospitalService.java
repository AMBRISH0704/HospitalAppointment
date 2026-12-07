package com.hospital.server;

import com.hospital.model.Appointment;
import com.hospital.model.Doctor;
import com.hospital.model.Patient;
import com.hospital.protocol.Protocol;
import com.hospital.storage.FileStorageManager;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Thread-safe core service implementing hospital booking rules and persistent storage.
 */
public class HospitalService {
    private final FileStorageManager storage;
    private final Map<String, Doctor> doctors;
    private final Map<String, Patient> patients;
    private final Map<String, Appointment> appointments;
    private int nextAppointmentNumber;

    public HospitalService(FileStorageManager storage) throws IOException {
        this.storage = storage;
        this.storage.initialize();
        this.doctors = this.storage.loadDoctors();
        this.patients = this.storage.loadPatients();
        this.appointments = this.storage.loadAppointments();
        this.nextAppointmentNumber = computeNextAppointmentNumber();
    }

    private int computeNextAppointmentNumber() {
        int max = 1000;
        for (String id : appointments.keySet()) {
            if (id.startsWith("APT-")) {
                try {
                    int num = Integer.parseInt(id.substring(4));
                    if (num > max) {
                        max = num;
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore non-numeric custom IDs.
                }
            }
        }
        return max + 1;
    }

    public synchronized List<String> handleRequest(String rawRequest) {
        List<String> response = new ArrayList<>();
        if (rawRequest == null || rawRequest.trim().isEmpty()) {
            response.add(Protocol.STATUS_ERROR + "|Empty request received.");
            return response;
        }

        String[] parts = rawRequest.split(Protocol.DELIMITER_REGEX, -1);
        String command = parts[0].trim().toUpperCase(Locale.ENGLISH);

        try {
            switch (command) {
                case Protocol.CMD_REGISTER_PATIENT:
                    return registerPatient(parts);
                case Protocol.CMD_VIEW_DOCTORS:
                    return viewDoctors();
                case Protocol.CMD_VIEW_DOCTOR_DETAILS:
                    return viewDoctorDetails(parts);
                case Protocol.CMD_VIEW_SLOTS:
                    return viewAvailableSlots(parts);
                case Protocol.CMD_BOOK_APPOINTMENT:
                    return bookAppointment(parts);
                case Protocol.CMD_VIEW_MY_APPOINTMENTS:
                    return viewMyAppointments(parts);
                case Protocol.CMD_CANCEL_APPOINTMENT:
                    return cancelAppointment(parts);
                case Protocol.CMD_SEARCH_DOCTOR:
                    return searchDoctorsBySpecialization(parts);
                case Protocol.CMD_EXIT:
                    response.add(Protocol.STATUS_OK + "|Goodbye!");
                    return response;
                default:
                    response.add(Protocol.STATUS_ERROR + "|Unknown command: " + command);
                    return response;
            }
        } catch (IOException e) {
            response.add(Protocol.STATUS_ERROR + "|Server storage error: " + e.getMessage());
            return response;
        }
    }

    private List<String> registerPatient(String[] parts) throws IOException {
        if (parts.length < 6) {
            return error("Usage: REGISTER_PATIENT|patientId|name|age|gender|phone");
        }
        String patientId = parts[1].trim().toUpperCase(Locale.ENGLISH);
        String name = parts[2].trim();
        String ageStr = parts[3].trim();
        String gender = parts[4].trim();
        String phone = parts[5].trim();

        if (!patientId.matches("^[A-Z0-9_-]{1,20}$")) {
            return error("Invalid Patient ID. Use 1-20 alphanumeric characters (e.g., P101).");
        }
        if (patients.containsKey(patientId)) {
            return error("Patient ID already exists: " + patientId);
        }
        if (name.isEmpty() || name.length() > 80) {
            return error("Invalid patient name.");
        }

        int age;
        try {
            age = Integer.parseInt(ageStr);
        } catch (NumberFormatException e) {
            return error("Invalid age. Please enter a numeric age.");
        }
        if (age < 1 || age > 120) {
            return error("Invalid age. Age must be between 1 and 120.");
        }

        if (gender.isEmpty() || !gender.matches("^[A-Za-z][A-Za-z -]{0,19}$")) {
            return error("Invalid gender. Please enter Male, Female, or Other.");
        }
        String normalizedGender = normalizeGender(gender);

        String digitsOnly = phone.replaceAll("[^0-9]", "");
        if (!phone.matches("^[0-9+()\\-\\s]{7,20}$") || digitsOnly.length() < 7 || digitsOnly.length() > 15) {
            return error("Invalid phone number. Enter 7-15 digits.");
        }

        Patient patient = new Patient(patientId, name, age, normalizedGender, phone);
        patients.put(patientId, patient);
        storage.savePatients(patients);

        return ok("Patient registered successfully! Patient ID: " + patientId);
    }

    private String normalizeGender(String gender) {
        String upper = gender.trim().toUpperCase(Locale.ENGLISH);
        if ("M".equals(upper) || "MALE".equals(upper)) {
            return "Male";
        }
        if ("F".equals(upper) || "FEMALE".equals(upper)) {
            return "Female";
        }
        if ("O".equals(upper) || "OTHER".equals(upper)) {
            return "Other";
        }
        return gender.trim();
    }

    private List<String> viewDoctors() {
        List<String> response = new ArrayList<>();
        response.add(Protocol.STATUS_OK + "|" + doctors.size());
        for (Doctor doctor : doctors.values()) {
            response.add(doctor.toRecordLine());
        }
        return response;
    }

    private List<String> viewDoctorDetails(String[] parts) {
        if (parts.length < 2 || parts[1].trim().isEmpty()) {
            return error("Doctor ID is required.");
        }
        String doctorId = parts[1].trim().toUpperCase(Locale.ENGLISH);
        Doctor doctor = doctors.get(doctorId);
        if (doctor == null) {
            return error("Doctor not found with ID: " + doctorId);
        }
        List<String> response = new ArrayList<>();
        response.add(Protocol.STATUS_OK + "|Doctor details found");
        response.add(doctor.toRecordLine() + "|" + String.join(", ", Doctor.DEFAULT_TIME_SLOTS));
        return response;
    }

    private List<String> viewAvailableSlots(String[] parts) {
        if (parts.length < 3) {
            return error("Doctor ID and Date (YYYY-MM-DD) are required.");
        }
        String doctorId = parts[1].trim().toUpperCase(Locale.ENGLISH);
        String dateStr = parts[2].trim();

        Doctor doctor = doctors.get(doctorId);
        if (doctor == null) {
            return error("Invalid Doctor ID: " + doctorId);
        }

        LocalDate date = parseAndValidateDate(dateStr);
        if (date == null) {
            return error("Invalid date '" + dateStr + "'. Use YYYY-MM-DD for today or a future date.");
        }

        String canonicalDate = date.toString();
        int availableCount = 0;
        List<String> slotRows = new ArrayList<>();
        for (String slot : Doctor.DEFAULT_TIME_SLOTS) {
            boolean occupied = isSlotOccupied(doctorId, canonicalDate, slot);
            if (!occupied) {
                availableCount++;
            }
            slotRows.add(slot + "|" + (occupied ? "BOOKED" : "AVAILABLE"));
        }

        List<String> response = new ArrayList<>();
        response.add(Protocol.STATUS_OK + "|" + doctor.getName() + " (" + doctor.getDoctorId() + ") on "
                + canonicalDate + " - " + availableCount + " of " + Doctor.DEFAULT_TIME_SLOTS.size() + " slots available");
        response.addAll(slotRows);
        return response;
    }

    private List<String> bookAppointment(String[] parts) throws IOException {
        if (parts.length < 5) {
            return error("Patient ID, Doctor ID, Date, and Time are required.");
        }
        String patientId = parts[1].trim().toUpperCase(Locale.ENGLISH);
        String doctorId = parts[2].trim().toUpperCase(Locale.ENGLISH);
        String dateStr = parts[3].trim();
        String rawTime = parts[4].trim();

        Patient patient = patients.get(patientId);
        if (patient == null) {
            return error("Patient ID not found: " + patientId + ". Please register the patient first.");
        }

        Doctor doctor = doctors.get(doctorId);
        if (doctor == null) {
            return error("Invalid Doctor ID: " + doctorId + ". Please choose an existing doctor.");
        }

        LocalDate date = parseAndValidateDate(dateStr);
        if (date == null) {
            return error("Invalid appointment date '" + dateStr + "'. Use YYYY-MM-DD (today or future date).");
        }
        String canonicalDate = date.toString();

        String canonicalTime = Protocol.normalizeTimeSlot(rawTime);
        if (canonicalTime == null || !Doctor.DEFAULT_TIME_SLOTS.contains(canonicalTime)) {
            return error("Invalid time slot '" + rawTime + "'. Available slots: "
                    + String.join(", ", Doctor.DEFAULT_TIME_SLOTS));
        }

        if (isSlotOccupied(doctorId, canonicalDate, canonicalTime)) {
            return error("Slot already occupied: " + doctor.getName() + " (" + doctorId + ") on "
                    + canonicalDate + " at " + canonicalTime + ".");
        }

        String appointmentId = generateUniqueAppointmentId();
        Appointment appointment = new Appointment(
                appointmentId,
                patientId,
                doctorId,
                canonicalDate,
                canonicalTime,
                Appointment.STATUS_BOOKED
        );
        appointments.put(appointmentId, appointment);
        storage.saveAppointments(appointments);

        List<String> response = new ArrayList<>();
        response.add(Protocol.STATUS_OK + "|Appointment booked successfully! Appointment ID: " + appointmentId);
        response.add(String.join("|",
                appointmentId,
                patientId,
                patient.getName(),
                doctorId,
                doctor.getName(),
                doctor.getSpecialization(),
                canonicalDate,
                canonicalTime,
                Appointment.STATUS_BOOKED));
        return response;
    }

    private List<String> viewMyAppointments(String[] parts) {
        if (parts.length < 2 || parts[1].trim().isEmpty()) {
            return error("Patient ID is required.");
        }
        String patientId = parts[1].trim().toUpperCase(Locale.ENGLISH);
        if (!patients.containsKey(patientId)) {
            return error("Patient ID not found: " + patientId);
        }

        List<String> rows = new ArrayList<>();
        for (Appointment appointment : appointments.values()) {
            if (appointment.getPatientId().equalsIgnoreCase(patientId)) {
                Doctor doctor = doctors.get(appointment.getDoctorId().toUpperCase(Locale.ENGLISH));
                String doctorName = doctor != null ? doctor.getName() : appointment.getDoctorId();
                String specialization = doctor != null ? doctor.getSpecialization() : "Unknown";
                rows.add(String.join("|",
                        appointment.getAppointmentId(),
                        appointment.getPatientId(),
                        appointment.getDoctorId(),
                        doctorName,
                        specialization,
                        appointment.getDate(),
                        appointment.getTime(),
                        appointment.getStatus()));
            }
        }

        List<String> response = new ArrayList<>();
        response.add(Protocol.STATUS_OK + "|" + rows.size());
        response.addAll(rows);
        return response;
    }

    private List<String> cancelAppointment(String[] parts) throws IOException {
        if (parts.length < 2 || parts[1].trim().isEmpty()) {
            return error("Appointment ID is required.");
        }
        String appointmentId = parts[1].trim().toUpperCase(Locale.ENGLISH);
        String patientId = parts.length >= 3 ? parts[2].trim().toUpperCase(Locale.ENGLISH) : "";

        Appointment appointment = appointments.get(appointmentId);
        if (appointment == null) {
            return error("Appointment not found with ID: " + appointmentId);
        }
        if (!patientId.isEmpty() && !appointment.getPatientId().equalsIgnoreCase(patientId)) {
            return error("Appointment " + appointmentId + " does not belong to Patient " + patientId + ".");
        }
        if (!appointment.isBooked()) {
            return error("Appointment " + appointmentId + " is already cancelled.");
        }

        appointment.setStatus(Appointment.STATUS_CANCELLED);
        storage.saveAppointments(appointments);

        return ok("Appointment " + appointmentId + " cancelled successfully. Slot on "
                + appointment.getDate() + " at " + appointment.getTime() + " is now open.");
    }

    private List<String> searchDoctorsBySpecialization(String[] parts) {
        if (parts.length < 2 || parts[1].trim().isEmpty()) {
            return error("Specialization search keyword is required.");
        }
        String keyword = parts[1].trim().toLowerCase(Locale.ENGLISH);

        List<String> matches = new ArrayList<>();
        for (Doctor doctor : doctors.values()) {
            if (doctor.getSpecialization().toLowerCase(Locale.ENGLISH).contains(keyword)) {
                matches.add(doctor.toRecordLine());
            }
        }

        List<String> response = new ArrayList<>();
        response.add(Protocol.STATUS_OK + "|" + matches.size());
        response.addAll(matches);
        return response;
    }

    private boolean isSlotOccupied(String doctorId, String date, String time) {
        for (Appointment appointment : appointments.values()) {
            if (appointment.isBooked()
                    && appointment.getDoctorId().equalsIgnoreCase(doctorId)
                    && appointment.getDate().equals(date)
                    && appointment.getTime().equalsIgnoreCase(time)) {
                return true;
            }
        }
        return false;
    }

    private LocalDate parseAndValidateDate(String dateStr) {
        try {
            LocalDate date = LocalDate.parse(dateStr);
            if (date.isBefore(LocalDate.now())) {
                return null;
            }
            return date;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private String generateUniqueAppointmentId() {
        String candidate;
        do {
            candidate = "APT-" + nextAppointmentNumber++;
        } while (appointments.containsKey(candidate));
        return candidate;
    }

    private List<String> ok(String message) {
        List<String> list = new ArrayList<>(1);
        list.add(Protocol.STATUS_OK + "|" + message);
        return list;
    }

    private List<String> error(String message) {
        List<String> list = new ArrayList<>(1);
        list.add(Protocol.STATUS_ERROR + "|" + message);
        return list;
    }
}
