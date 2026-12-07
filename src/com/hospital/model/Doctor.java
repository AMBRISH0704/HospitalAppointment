package com.hospital.model;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Represents a doctor in the hospital system.
 */
public class Doctor {
    public static final List<String> DEFAULT_TIME_SLOTS = Collections.unmodifiableList(Arrays.asList(
            "09:00 AM",
            "10:00 AM",
            "11:00 AM",
            "12:00 PM",
            "02:00 PM",
            "03:00 PM",
            "04:00 PM",
            "05:00 PM"
    ));

    private final String doctorId;
    private final String name;
    private final String specialization;
    private final String qualification;
    private final String availableDays;
    private final String roomNumber;

    public Doctor(String doctorId, String name, String specialization,
                  String qualification, String availableDays, String roomNumber) {
        this.doctorId = doctorId;
        this.name = name;
        this.specialization = specialization;
        this.qualification = qualification;
        this.availableDays = availableDays;
        this.roomNumber = roomNumber;
    }

    public String getDoctorId() {
        return doctorId;
    }

    public String getName() {
        return name;
    }

    public String getSpecialization() {
        return specialization;
    }

    public String getQualification() {
        return qualification;
    }

    public String getAvailableDays() {
        return availableDays;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public String toRecordLine() {
        return String.join("|", doctorId, name, specialization, qualification, availableDays, roomNumber);
    }

    public static Doctor fromRecordLine(String line) {
        String[] parts = line.split("\\|", -1);
        if (parts.length < 6) {
            throw new IllegalArgumentException("Invalid doctor record: " + line);
        }
        return new Doctor(
                parts[0].trim(),
                parts[1].trim(),
                parts[2].trim(),
                parts[3].trim(),
                parts[4].trim(),
                parts[5].trim()
        );
    }
}
