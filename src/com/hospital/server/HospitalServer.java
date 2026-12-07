package com.hospital.server;

import com.hospital.protocol.Protocol;
import com.hospital.storage.FileStorageManager;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Multithreaded TCP Server for the Hospital Appointment Booking System.
 * Listens on port 5000 by default and persists records to text files.
 */
public class HospitalServer {
    private final int port;
    private final Path dataDir;
    private final ExecutorService clientPool;
    private volatile boolean running;
    private ServerSocket serverSocket;

    public HospitalServer(int port, Path dataDir) {
        this.port = port;
        this.dataDir = dataDir;
        this.clientPool = Executors.newCachedThreadPool();
    }

    public int getBoundPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : port;
    }

    public void start() throws IOException {
        FileStorageManager storageManager = new FileStorageManager(dataDir);
        HospitalService service = new HospitalService(storageManager);

        serverSocket = new ServerSocket(port);
        running = true;
        System.out.println("====================================================");
        System.out.println("  Hospital Appointment Booking TCP Server Started");
        System.out.println("  Listening Port : " + serverSocket.getLocalPort());
        System.out.println("  Data Directory : " + dataDir.toAbsolutePath());
        System.out.println("  Status         : Waiting for client connections...");
        System.out.println("  Tip            : Run .\\run-client.bat in another terminal to interact.");
        System.out.println("====================================================");

        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                clientPool.submit(new ClientHandler(clientSocket, service));
            } catch (IOException e) {
                if (running) {
                    System.err.println("[Server] Error accepting client: " + e.getMessage());
                }
            }
        }
    }

    public void stop() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
        clientPool.shutdownNow();
    }

    public static void main(String[] args) {
        int port = Protocol.DEFAULT_PORT;
        Path dataDir = Paths.get("data");

        if (args.length >= 1) {
            port = Integer.parseInt(args[0]);
        }
        if (args.length >= 2) {
            dataDir = Paths.get(args[1]);
        }

        HospitalServer server = new HospitalServer(port, dataDir);
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        try {
            server.start();
        } catch (IOException e) {
            System.err.println("[Server] Failed to start on port " + port + ": " + e.getMessage());
            System.exit(1);
        }
    }
}
