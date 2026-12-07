package com.hospital.server;

import com.hospital.protocol.Protocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Handles a single connected TCP client on a dedicated thread.
 */
public class ClientHandler implements Runnable {
    private final Socket clientSocket;
    private final HospitalService service;

    public ClientHandler(Socket clientSocket, HospitalService service) {
        this.clientSocket = clientSocket;
        this.service = service;
    }

    @Override
    public void run() {
        String remoteAddress = clientSocket.getRemoteSocketAddress().toString();
        System.out.println("[Server] Client connected: " + remoteAddress
                + " (Thread: " + Thread.currentThread().getName() + ")");
        try (
                Socket socket = this.clientSocket;
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)
        ) {
            String request;
            while ((request = in.readLine()) != null) {
                List<String> responseLines = service.handleRequest(request);
                String summary = responseLines.isEmpty() ? "" : responseLines.get(0);
                System.out.println("[Server] " + remoteAddress + " -> " + request + " => " + summary);
                for (String line : responseLines) {
                    out.println(line);
                }
                out.println(Protocol.END_OF_RESPONSE);

                if (request.trim().toUpperCase().startsWith(Protocol.CMD_EXIT)) {
                    break;
                }
            }
        } catch (IOException e) {
            System.err.println("[Server] Connection error with " + remoteAddress + ": " + e.getMessage());
        } finally {
            System.out.println("[Server] Client disconnected: " + remoteAddress);
        }
    }
}
