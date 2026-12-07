package com.hospital;

import com.hospital.protocol.Protocol;
import com.hospital.server.HospitalServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

/**
 * End-to-end TCP integration test suite for the Hospital Appointment Booking System.
 */
public class HospitalSystemTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        Path tempDataDir = Files.createTempDirectory("hospital-tcp-test-");
        try {
            runAllTests(tempDataDir);
        } finally {
            deleteRecursively(tempDataDir);
        }

        System.out.println("\n====================================================");
        System.out.printf("Test Summary: %d passed, %d failed%n", passed, failed);
        System.out.println("====================================================");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void runAllTests(Path dataDir) throws Exception {
        HospitalServer server = startServerAsync(0, dataDir);
        int port = waitForBoundPort(server);
        String futureDate = LocalDate.now().plusDays(3).toString();
        String pastDate = LocalDate.now().minusDays(1).toString();

        try {
            // 1. Register patients & validate rejection rules
            List<String> reg1 = sendTcp("localhost", port,
                    "REGISTER_PATIENT|P101|Aarav Sharma|29|Male|9876543210");
            assertOk("Register patient P101", reg1);

            List<String> regDup = sendTcp("localhost", port,
                    "REGISTER_PATIENT|P101|Duplicate User|30|Male|9876543210");
            assertError("Reject duplicate Patient ID", regDup);

            List<String> regBadAge = sendTcp("localhost", port,
                    "REGISTER_PATIENT|P102|Invalid Age|150|Female|9876543210");
            assertError("Reject invalid age > 120", regBadAge);

            List<String> reg2 = sendTcp("localhost", port,
                    "REGISTER_PATIENT|P102|Meera Nair|26|Female|+91-9876501234");
            assertOk("Register patient P102", reg2);

            // 2. View doctors & details & specialization search
            List<String> docs = sendTcp("localhost", port, "VIEW_DOCTORS");
            assertOk("View available doctors", docs);
            assertTrue("Contains 4 sample doctors", docs.size() == 5
                    && docs.get(1).contains("D101|Dr. Arun|Cardiologist")
                    && docs.get(2).contains("D102|Dr. Priya|Dermatologist")
                    && docs.get(3).contains("D103|Dr. Rahul|Neurologist")
                    && docs.get(4).contains("D104|Dr. Sneha|General Physician"));

            List<String> docDetails = sendTcp("localhost", port, "VIEW_DOCTOR_DETAILS|D101");
            assertOk("View doctor D101 details", docDetails);
            assertTrue("Doctor details include slots", docDetails.size() == 2 && docDetails.get(1).contains("09:00 AM"));

            List<String> badDocDetails = sendTcp("localhost", port, "VIEW_DOCTOR_DETAILS|D999");
            assertError("Reject unknown Doctor ID", badDocDetails);

            List<String> searchNeuro = sendTcp("localhost", port, "SEARCH_DOCTOR|neuro");
            assertOk("Search specialization 'neuro'", searchNeuro);
            assertTrue("Found Dr. Rahul", searchNeuro.size() == 2 && searchNeuro.get(1).contains("D103|Dr. Rahul"));

            // 3. View slots, book appointment, and check rules
            List<String> slotsBefore = sendTcp("localhost", port, "VIEW_SLOTS|D101|" + futureDate);
            assertOk("View available slots", slotsBefore);
            assertTrue("8 slots returned", slotsBefore.size() == 9);

            List<String> book1 = sendTcp("localhost", port,
                    "BOOK_APPOINTMENT|P101|D101|" + futureDate + "|10:00 AM");
            assertOk("Book appointment P101 with D101 at 10:00 AM", book1);
            String aptId1 = extractAppointmentId(book1);
            assertTrue("Generated Appointment ID APT-1001", "APT-1001".equals(aptId1));

            // Duplicate slot rejection
            List<String> dupSlot = sendTcp("localhost", port,
                    "BOOK_APPOINTMENT|P102|D101|" + futureDate + "|10:00");
            assertError("Prevent duplicate booking for same doctor/date/time (24h normalization)", dupSlot);

            // Same patient booking different doctor
            List<String> bookDiffDoc = sendTcp("localhost", port,
                    "BOOK_APPOINTMENT|P101|D102|" + futureDate + "|14:00");
            assertOk("Allow patient P101 to book different doctor D102", bookDiffDoc);
            String aptId2 = extractAppointmentId(bookDiffDoc);
            assertTrue("Unique Appointment ID APT-1002", !aptId1.equals(aptId2));

            // Reject invalid inputs
            assertError("Reject unregistered patient",
                    sendTcp("localhost", port, "BOOK_APPOINTMENT|P999|D101|" + futureDate + "|11:00 AM"));
            assertError("Reject non-existent doctor",
                    sendTcp("localhost", port, "BOOK_APPOINTMENT|P101|D999|" + futureDate + "|11:00 AM"));
            assertError("Reject past date",
                    sendTcp("localhost", port, "BOOK_APPOINTMENT|P101|D101|" + pastDate + "|11:00 AM"));
            assertError("Reject invalid date format",
                    sendTcp("localhost", port, "BOOK_APPOINTMENT|P101|D101|2026/99/99|11:00 AM"));
            assertError("Reject impossible calendar date (Feb 30)",
                    sendTcp("localhost", port, "BOOK_APPOINTMENT|P101|D101|2027-02-30|11:00 AM"));
            assertError("Reject invalid time slot",
                    sendTcp("localhost", port, "BOOK_APPOINTMENT|P101|D101|" + futureDate + "|01:00 PM"));

            // View my appointments
            List<String> myApts = sendTcp("localhost", port, "VIEW_MY_APPOINTMENTS|P101");
            assertOk("View P101 appointments", myApts);
            assertTrue("P101 has 2 appointments", myApts.size() == 3);

            // Cancel appointment and re-book same slot
            List<String> cancelResp = sendTcp("localhost", port, "CANCEL_APPOINTMENT|" + aptId1);
            assertOk("Cancel appointment " + aptId1, cancelResp);
            assertError("Reject cancelling already cancelled appointment",
                    sendTcp("localhost", port, "CANCEL_APPOINTMENT|" + aptId1));

            List<String> rebookResp = sendTcp("localhost", port,
                    "BOOK_APPOINTMENT|P102|D101|" + futureDate + "|10:00 AM");
            assertOk("Re-book freed slot after cancellation", rebookResp);

            // 4. Concurrency test: 10 simultaneous clients racing for D103 at 03:00 PM
            int threads = 10;
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            List<Callable<Boolean>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                tasks.add(() -> {
                    List<String> r = sendTcp("localhost", port,
                            "BOOK_APPOINTMENT|P102|D103|" + futureDate + "|03:00 PM");
                    return !r.isEmpty() && r.get(0).startsWith("OK|");
                });
            }
            List<Future<Boolean>> futures = pool.invokeAll(tasks);
            pool.shutdown();
            int winners = 0;
            for (Future<Boolean> f : futures) {
                if (f.get()) {
                    winners++;
                }
            }
            assertTrue("Concurrent race allows exactly 1 winner out of 10", winners == 1);
        } finally {
            server.stop();
        }

        // 5. Persistence across server restart
        HospitalServer restartedServer = startServerAsync(0, dataDir);
        int restartedPort = waitForBoundPort(restartedServer);
        try {
            List<String> persistedApts = sendTcp("localhost", restartedPort, "VIEW_MY_APPOINTMENTS|P101");
            assertOk("Load persisted appointments after server restart", persistedApts);
            assertTrue("P101 still has 2 appointments after restart", persistedApts.size() == 3);

            List<String> dupAfterRestart = sendTcp("localhost", restartedPort,
                    "BOOK_APPOINTMENT|P101|D101|" + futureDate + "|10:00 AM");
            assertError("Occupied slot remains blocked after restart", dupAfterRestart);

            List<String> newBooking = sendTcp("localhost", restartedPort,
                    "BOOK_APPOINTMENT|P101|D104|" + futureDate + "|05:00 PM");
            assertOk("New booking after restart succeeds with monotonic ID", newBooking);
            String newId = extractAppointmentId(newBooking);
            assertTrue("Post-restart Appointment ID >= APT-1005",
                    Integer.parseInt(newId.substring(4)) >= 1005);
        } finally {
            restartedServer.stop();
        }
    }

    private static HospitalServer startServerAsync(int port, Path dataDir) {
        HospitalServer server = new HospitalServer(port, dataDir);
        Thread thread = new Thread(() -> {
            try {
                server.start();
            } catch (IOException ignored) {
            }
        });
        thread.setDaemon(true);
        thread.start();
        return server;
    }

    private static int waitForBoundPort(HospitalServer server) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            int p = server.getBoundPort();
            if (p > 0) {
                return p;
            }
            Thread.sleep(50);
        }
        throw new IllegalStateException("Server did not bind within timeout.");
    }

    private static List<String> sendTcp(String host, int port, String request) throws IOException {
        try (
                Socket socket = new Socket(host, port);
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)
        ) {
            out.println(request);
            List<String> lines = new ArrayList<>();
            String line;
            while ((line = in.readLine()) != null) {
                if (Protocol.END_OF_RESPONSE.equals(line)) {
                    break;
                }
                lines.add(line);
            }
            return lines;
        }
    }

    private static String extractAppointmentId(List<String> response) {
        if (response.size() < 2) {
            return "";
        }
        return response.get(1).split("\\|", -1)[0];
    }

    private static void assertOk(String name, List<String> response) {
        boolean ok = !response.isEmpty() && response.get(0).startsWith("OK|");
        recordResult(name, ok, response.toString());
    }

    private static void assertError(String name, List<String> response) {
        boolean err = !response.isEmpty() && response.get(0).startsWith("ERROR|");
        recordResult(name, err, response.toString());
    }

    private static void assertTrue(String name, boolean condition) {
        recordResult(name, condition, "");
    }

    private static void recordResult(String name, boolean success, String detail) {
        if (success) {
            passed++;
            System.out.println("[PASS] " + name);
        } else {
            failed++;
            System.err.println("[FAIL] " + name + (detail.isEmpty() ? "" : " -> " + detail));
        }
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        }
    }
}
