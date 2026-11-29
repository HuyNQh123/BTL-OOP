package com.smartenvelope.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class BrevoEmailClient {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailClient.class);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String apiKey;
    private final String fromEmail;
    private final URI apiUrl;

    public BrevoEmailClient(@Value("${app.mail.brevo.api-key:}") String apiKey,
            @Value("${app.mail.brevo.from-email:}") String fromEmail,
            @Value("${app.mail.brevo.api-url:https://api.brevo.com/v3/smtp/email}") String apiUrl) {
        this.apiKey = apiKey;
        this.fromEmail = fromEmail;
        this.apiUrl = URI.create(apiUrl);
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank() && fromEmail != null && !fromEmail.isBlank();
    }

    public boolean send(String toEmail, String subject, String body) {
        if (!isConfigured()) {
            return false;
        }
        try {
            String payload = objectMapper.writeValueAsString(Map.of(
                    "sender", Map.of("email", fromEmail, "name", "SmartEnvelope"),
                    "to", List.of(Map.of("email", toEmail)),
                    "subject", subject,
                    "textContent", body));
            HttpRequest request = HttpRequest.newBuilder(apiUrl)
                    .timeout(Duration.ofSeconds(15))
                    .header("api-key", apiKey)
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            int status = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status >= 200 && status < 300) {
                return true;
            }
            log.warn("Brevo từ chối gửi email (HTTP {}).", status);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Gửi email qua Brevo bị gián đoạn.");
        } catch (IOException | RuntimeException exception) {
            log.warn("Không thể gửi email qua Brevo: {}", exception.getClass().getSimpleName());
        }
        return false;
    }
}
