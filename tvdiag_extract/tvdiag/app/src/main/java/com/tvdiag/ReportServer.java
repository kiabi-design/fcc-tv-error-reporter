package com.tvdiag;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.function.Supplier;

/** Отдаёт отчёт в домашней сети, только пока открыт главный экран. */
final class ReportServer {
    private ServerSocket server;

    /** @return адрес для браузера */
    String start(Supplier<String> report) throws IOException {
        stop();
        String token = String.format("%06d", new SecureRandom().nextInt(1000000));
        ServerSocket s = new ServerSocket(8765);
        server = s;
        new Thread(() -> {
            while (!s.isClosed()) {
                try (Socket client = s.accept()) {
                    client.setSoTimeout(3000);
                    String request = new BufferedReader(new InputStreamReader(client.getInputStream())).readLine();
                    boolean ok = request != null && request.startsWith("GET /" + token + " ");
                    byte[] body = (ok ? report.get() : "not found").getBytes(StandardCharsets.UTF_8);
                    OutputStream out = client.getOutputStream();
                    out.write(("HTTP/1.1 " + (ok ? "200 OK" : "404 Not Found")
                            + "\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + body.length
                            + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    out.write(body);
                    out.flush();
                } catch (IOException ignored) {
                }
            }
        }).start();
        return "http://" + address() + ":8765/" + token;
    }

    void stop() {
        if (server != null) {
            try { server.close(); } catch (IOException ignored) { }
            server = null;
        }
    }

    private static String address() throws SocketException {
        for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            for (InetAddress a : Collections.list(n.getInetAddresses())) {
                if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
            }
        }
        return "IP-телевизора";
    }
}
