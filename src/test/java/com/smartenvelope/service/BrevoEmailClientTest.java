package com.smartenvelope.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class BrevoEmailClientTest {

    @Test
    void sendsPlainTextEmailToBrevoApi() throws Exception {
        AtomicReference<String> apiKey = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v3/smtp/email", exchange -> {
            apiKey.set(exchange.getRequestHeaders().getFirst("api-key"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(201, -1);
            exchange.close();
        });
        server.start();
        try {
            BrevoEmailClient client = new BrevoEmailClient("test-key", "sender@example.com",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/v3/smtp/email");

            assertThat(client.send("recipient@example.com", "Mã xác minh", "Mã: 123456")).isTrue();
            assertThat(apiKey.get()).isEqualTo("test-key");
            JsonNode payload = new ObjectMapper().readTree(requestBody.get());
            assertThat(payload.path("sender").path("email").asText()).isEqualTo("sender@example.com");
            assertThat(payload.path("to").get(0).path("email").asText()).isEqualTo("recipient@example.com");
            assertThat(payload.path("subject").asText()).isEqualTo("Mã xác minh");
            assertThat(payload.path("textContent").asText()).isEqualTo("Mã: 123456");
        } finally {
            server.stop(0);
        }
    }
}
