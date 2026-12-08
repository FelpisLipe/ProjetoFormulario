package com.felpslipe;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.SimpleFileServer;
import jakarta.mail.*;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);
            server.createContext("/", SimpleFileServer.createFileHandler(Path.of("view").toAbsolutePath()));
            server.createContext("/form", new CoolHandler());
            server.start();
            System.out.println("Server started on port 8000");

        } catch (IOException e) {
            System.out.println("Error starting the server: " + e.getMessage());
        }
    }


    static class CoolHandler implements HttpHandler {
        private static final int MAX_BODY_BYTES = 16_384;
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if(exchange.getRequestMethod().equalsIgnoreCase("POST")) {
                String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
                if (contentType == null || !contentType.toLowerCase().startsWith("application/x-www-form-urlencoded")) {
                    send(exchange, 415, "Expected form-encoded data");
                    return;
                }

                byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
                if (body.length > MAX_BODY_BYTES) {
                    send(exchange, 413, "Form submission is too large");
                    return;
                }

                Map<String, String> form;
                try {
                    Map<String, String> fields = new HashMap<>();
                    String formBody = new String(body, StandardCharsets.UTF_8);
                    for (String pair : formBody.split("&")) {
                        String[] parts = pair.split("=", 2);
                        String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
                        String value = parts.length > 1
                                ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                                : "";

                        fields.put(key, value);
                    }
                    form = fields;
                } catch (IllegalArgumentException e) {
                    send(exchange, 400, "Invalid form data");
                    return;
                }

                String name = normalize(form.getOrDefault("name", ""));
                String address = normalize(form.getOrDefault("address", ""));
                String number = normalize(form.getOrDefault("number", ""));
                String product = normalize(form.getOrDefault("product", ""));

                if (name.isEmpty() || address.isEmpty()
                        || number.isEmpty() || product.isEmpty()) {
                    send(exchange, 400, "Please fill in all fields");
                    return;
                }

                send(exchange, 200, "Thanks — your message was received.");
                String msg = """
                        Aqui estão as informações: <br>
                        Nome: %s<br>
                        Endereço: %s<br>
                        WhatsApp: %s<br>
                        Produto/Serviço: %s
                        """.formatted(name, address, number, product);
                try {
                    Email.send(msg);
                } catch (MessagingException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }

    private static void send(HttpExchange exchange, int status, String text)
            throws IOException {
        byte[] response = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(status, response.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(response);
        }
    }

    private static String normalize(String text) {
        return text.trim().replace("<", "&lt;").replace(">", "&gt;");
    }
}