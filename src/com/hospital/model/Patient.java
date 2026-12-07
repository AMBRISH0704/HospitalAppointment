package com.hospital.model;

/**
 * Represents a registered patient in the hospital system.
 */
public class Patient {
    private final String patientId;
    private final String name;
    private final int age;
    private final String gender;
    private final String phoneNumber;

    public Patient(String patientId, String name, int age, String gender, String phoneNumber) {
        this.patientId = patientId;
        this.name = name;
        this.age = age;
        this.gender = gender;
        this.phoneNumber = phoneNumber;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getName() {
        return name;
    }

    public int getAge() {
        return age;
    }

    public String getGender() {
        return gender;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String toRecordLine() {
        return String.join("|", patientId, name, String.valueOf(age), gender, phoneNumber);
    }

    public static Patient fromRecordLine(String line) {
        String[] parts = line.split("\\|", -1);
        if (parts.length < 5) {
            throw new IllegalArgumentException("Invalid patient record: " + line);
        }
        return new Patient(
                parts[0].trim(),
                parts[1].trim(),
                Integer.parseInt(parts[2].trim()),
                parts[3].trim(),
                parts[4].trim()
        );
    }
}
