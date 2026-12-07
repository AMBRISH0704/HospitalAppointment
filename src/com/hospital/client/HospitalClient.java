package com.hospital.client;

import com.hospital.protocol.Protocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Terminal-based TCP Client for the Hospital Appointment Booking System.
 */
public class HospitalClient {
    private final String host;
    private final int port;

    public HospitalClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void start() {
        System.out.println("Connecting to Hospital Server at " + host + ":" + port + "...");
        try (
                Socket socket = new Socket(host, port);
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
                Scanner scanner = new Scanner(System.in)
        ) {
            System.out.println("Connected successfully!");
            boolean running = true;
            while (running) {
                printMenu();
                if (!scanner.hasNextLine()) {
                    break;
                }
                String choice = scanner.nextLine().trim();
                switch (choice) {
                    case "1":
                        handleRegisterPatient(scanner, out, in);
                        break;
                    case "2":
                        handleViewDoctors(out, in);
                        break;
                    case "3":
                        handleViewDoctorDetails(scanner, out, in);
                        break;
                    case "4":
                        handleViewAvailableSlots(scanner, out, in);
                        break;
                    case "5":
                        handleBookAppointment(scanner, out, in);
                        break;
                    case "6":
                        handleViewMyAppointments(scanner, out, in);
                        break;
                    case "7":
                        handleCancelAppointment(scanner, out, in);
                        break;
                    case "8":
                        handleSearchDoctor(scanner, out, in);
                        break;
                    case "9":
                        handleExit(out, in);
                        running = false;
                        break;
                    default:
                        System.out.println("\n[Error] Invalid option. Please enter a number from 1 to 9.");
                }
            }
        } catch (IOException e) {
            System.err.println("\n[Connection Error] Unable to communicate with server at "
                    + host + ":" + port + " - " + e.getMessage());
            System.err.println("Make sure HospitalServer is running (e.g., run .\\run-server.bat in another terminal, or .\\start-app.bat).");
        }
    }

    private void printMenu() {
        System.out.println("\n====================================================");
        System.out.println("       HOSPITAL APPOINTMENT BOOKING SYSTEM");
        System.out.println("====================================================");
        System.out.println("  1. Register Patient");
        System.out.println("  2. View Available Doctors");
        System.out.println("  3. View Doctor Details");
        System.out.println("  4. View Available Appointment Slots");
        System.out.println("  5. Book an Appointment");
        System.out.println("  6. View My Appointments");
        System.out.println("  7. Cancel an Appointment");
        System.out.println("  8. Search Doctor by Specialization");
        System.out.println("  9. Exit");
        System.out.println("====================================================");
        System.out.print("Enter your choice (1-9): ");
        System.out.flush();
    }

    private void handleRegisterPatient(Scanner scanner, PrintWriter out, BufferedReader in) throws IOException {
        System.out.println("\n--- Patient Registration ---");
        String patientId = promptSafe(scanner, "Patient ID (e.g., P101): ");
        String name = promptSafe(scanner, "Patient Name: ");
        String age = promptSafe(scanner, "Age: ");
        String gender = promptSafe(scanner, "Gender (Male/Female/Other): ");
        String phone = promptSafe(scanner, "Phone Number: ");

        String request = String.join(Protocol.DELIMITER,
                Protocol.CMD_REGISTER_PATIENT, patientId, name, age, gender, phone);
        List<String> response = sendRequest(out, in, request);
        printHeaderStatus(response);
    }

    private void handleViewDoctors(PrintWriter out, BufferedReader in) throws IOException {
        List<String> response = sendRequest(out, in, Protocol.CMD_VIEW_DOCTORS);
        if (!isOk(response)) {
            printHeaderStatus(response);
            return;
        }
        System.out.println("\n--- Available Doctors ---");
        if (response.size() <= 1) {
            System.out.println("No doctors available.");
            return;
        }
        System.out.printf("%-8s %-18s %-20s %-14s%n", "ID", "Name", "Specialization", "Room");
        System.out.println("----------------------------------------------------------------");
        for (int i = 1; i < response.size(); i++) {
            String[] cols = response.get(i).split(Protocol.DELIMITER_REGEX, -1);
            if (cols.length >= 6) {
                System.out.printf("%-8s %-18s %-20s %-14s%n", cols[0], cols[1], cols[2], cols[5]);
            }
        }
    }

    private void handleViewDoctorDetails(Scanner scanner, PrintWriter out, BufferedReader in) throws IOException {
        System.out.println("\n--- View Doctor Details ---");
        String doctorId = promptSafe(scanner, "Enter Doctor ID (e.g., D101): ");
        List<String> response = sendRequest(out, in,
                Protocol.CMD_VIEW_DOCTOR_DETAILS + Protocol.DELIMITER + doctorId);
        if (!isOk(response)) {
            printHeaderStatus(response);
            return;
        }
        if (response.size() > 1) {
            String[] cols = response.get(1).split(Protocol.DELIMITER_REGEX, -1);
            if (cols.length >= 7) {
                System.out.println("\nDoctor ID        : " + cols[0]);
                System.out.println("Name             : " + cols[1]);
                System.out.println("Specialization   : " + cols[2]);
                System.out.println("Qualification    : " + cols[3]);
                System.out.println("Available Days   : " + cols[4]);
                System.out.println("Room Number      : " + cols[5]);
                System.out.println("Consultation Slots: " + cols[6]);
            }
        }
    }

    private void handleViewAvailableSlots(Scanner scanner, PrintWriter out, BufferedReader in) throws IOException {
        System.out.println("\n--- View Available Appointment Slots ---");
        String doctorId = promptSafe(scanner, "Enter Doctor ID (e.g., D101): ");
        String date = promptSafe(scanner, "Enter Date (YYYY-MM-DD): ");
        List<String> response = sendRequest(out, in,
                String.join(Protocol.DELIMITER, Protocol.CMD_VIEW_SLOTS, doctorId, date));
        if (!isOk(response)) {
            printHeaderStatus(response);
            return;
        }
        System.out.println("\n" + getHeaderMessage(response));
        System.out.printf("%-12s %-12s%n", "Time Slot", "Status");
        System.out.println("------------------------");
        for (int i = 1; i < response.size(); i++) {
            String[] cols = response.get(i).split(Protocol.DELIMITER_REGEX, -1);
            if (cols.length >= 2) {
                System.out.printf("%-12s %-12s%n", cols[0], cols[1]);
            }
        }
    }

    private void handleBookAppointment(Scanner scanner, PrintWriter out, BufferedReader in) throws IOException {
        System.out.println("\n--- Book an Appointment ---");
        String patientId = promptSafe(scanner, "Patient ID (e.g., P101): ");
        String doctorId = promptSafe(scanner, "Doctor ID (e.g., D101): ");
        String date = promptSafe(scanner, "Appointment Date (YYYY-MM-DD): ");
        String time = promptSafe(scanner, "Appointment Time (e.g., 10:00 AM or 14:00): ");

        String request = String.join(Protocol.DELIMITER,
                Protocol.CMD_BOOK_APPOINTMENT, patientId, doctorId, date, time);
        List<String> response = sendRequest(out, in, request);
        printHeaderStatus(response);

        if (isOk(response) && response.size() > 1) {
            String[] cols = response.get(1).split(Protocol.DELIMITER_REGEX, -1);
            if (cols.length >= 9) {
                System.out.println("  Appointment ID : " + cols[0]);
                System.out.println("  Patient        : " + cols[2] + " (" + cols[1] + ")");
                System.out.println("  Doctor         : " + cols[4] + " (" + cols[3] + " - " + cols[5] + ")");
                System.out.println("  Date & Time    : " + cols[6] + " at " + cols[7]);
                System.out.println("  Status         : " + cols[8]);
            }
        }
    }

    private void handleViewMyAppointments(Scanner scanner, PrintWriter out, BufferedReader in) throws IOException {
        System.out.println("\n--- View My Appointments ---");
        String patientId = promptSafe(scanner, "Enter Patient ID (e.g., P101): ");
        List<String> response = sendRequest(out, in,
                Protocol.CMD_VIEW_MY_APPOINTMENTS + Protocol.DELIMITER + patientId);
        if (!isOk(response)) {
            printHeaderStatus(response);
            return;
        }
        if (response.size() <= 1) {
            System.out.println("No appointments found for Patient ID: " + patientId);
            return;
        }
        System.out.printf("%-10s %-8s %-14s %-18s %-12s %-10s %-10s%n",
                "Apt ID", "Doc ID", "Doctor", "Specialization", "Date", "Time", "Status");
        System.out.println("--------------------------------------------------------------------------------------");
        for (int i = 1; i < response.size(); i++) {
            String[] cols = response.get(i).split(Protocol.DELIMITER_REGEX, -1);
            if (cols.length >= 8) {
                System.out.printf("%-10s %-8s %-14s %-18s %-12s %-10s %-10s%n",
                        cols[0], cols[2], cols[3], cols[4], cols[5], cols[6], cols[7]);
            }
        }
    }

    private void handleCancelAppointment(Scanner scanner, PrintWriter out, BufferedReader in) throws IOException {
        System.out.println("\n--- Cancel an Appointment ---");
        String appointmentId = promptSafe(scanner, "Enter Appointment ID (e.g., APT-1001): ");
        List<String> response = sendRequest(out, in,
                Protocol.CMD_CANCEL_APPOINTMENT + Protocol.DELIMITER + appointmentId);
        printHeaderStatus(response);
    }

    private void handleSearchDoctor(Scanner scanner, PrintWriter out, BufferedReader in) throws IOException {
        System.out.println("\n--- Search Doctor by Specialization ---");
        String keyword = promptSafe(scanner, "Enter Specialization (e.g., Cardiologist): ");
        List<String> response = sendRequest(out, in,
                Protocol.CMD_SEARCH_DOCTOR + Protocol.DELIMITER + keyword);
        if (!isOk(response)) {
            printHeaderStatus(response);
            return;
        }
        if (response.size() <= 1) {
            System.out.println("No doctors found matching specialization: " + keyword);
            return;
        }
        System.out.printf("%-8s %-18s %-20s %-14s%n", "ID", "Name", "Specialization", "Room");
        System.out.println("----------------------------------------------------------------");
        for (int i = 1; i < response.size(); i++) {
            String[] cols = response.get(i).split(Protocol.DELIMITER_REGEX, -1);
            if (cols.length >= 6) {
                System.out.printf("%-8s %-18s %-20s %-14s%n", cols[0], cols[1], cols[2], cols[5]);
            }
        }
    }

    private void handleExit(PrintWriter out, BufferedReader in) throws IOException {
        List<String> response = sendRequest(out, in, Protocol.CMD_EXIT);
        System.out.println("\n" + getHeaderMessage(response));
    }

    private String promptSafe(Scanner scanner, String label) throws IOException {
        while (true) {
            System.out.print(label);
            System.out.flush();
            if (!scanner.hasNextLine()) {
                throw new IOException("Input stream closed.");
            }
            String input = scanner.nextLine().trim();
            if (Protocol.containsReservedChars(input)) {
                System.out.println("[Error] Input cannot contain '|' character. Please try again.");
                continue;
            }
            return input;
        }
    }

    private List<String> sendRequest(PrintWriter out, BufferedReader in, String request) throws IOException {
        out.println(request);
        List<String> lines = new ArrayList<>();
        String line;
        while ((line = in.readLine()) != null) {
            if (Protocol.END_OF_RESPONSE.equals(line)) {
                break;
            }
            lines.add(line);
        }
        if (lines.isEmpty()) {
            throw new IOException("Server closed connection unexpectedly.");
        }
        return lines;
    }

    private boolean isOk(List<String> response) {
        return !response.isEmpty() && response.get(0).startsWith(Protocol.STATUS_OK + Protocol.DELIMITER);
    }

    private String getHeaderMessage(List<String> response) {
        if (response.isEmpty()) {
            return "";
        }
        String header = response.get(0);
        int idx = header.indexOf(Protocol.DELIMITER);
        return idx >= 0 ? header.substring(idx + 1) : header;
    }

    private void printHeaderStatus(List<String> response) {
        if (response.isEmpty()) {
            return;
        }
        String prefix = isOk(response) ? "[Success] " : "[Error] ";
        System.out.println("\n" + prefix + getHeaderMessage(response));
    }

    public static void main(String[] args) {
        String host = Protocol.DEFAULT_HOST;
        int port = Protocol.DEFAULT_PORT;
        if (args.length >= 1) {
            host = args[0];
        }
        if (args.length >= 2) {
            port = Integer.parseInt(args[1]);
        }
        new HospitalClient(host, port).start();
    }
}
