package com.smartenvelope.service;

import com.smartenvelope.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;

@Service
public class PasswordResetService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_ATTEMPTS = 5;
    private static final String PREFIX = "passwordReset.";
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public PasswordResetService(UserRepository users, PasswordEncoder passwordEncoder, EmailService emailService) {
        this.users = users; this.passwordEncoder = passwordEncoder; this.emailService = emailService;
    }

    public void requestCode(String email, HttpSession session) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        long now = Instant.now().getEpochSecond();
        Object sent = session.getAttribute(PREFIX + "sent");
        if (sent instanceof Long previous && previous > now - 60) throw new IllegalArgumentException("Vui lòng đợi 60 giây trước khi thử lại.");
        session.setAttribute(PREFIX + "sent", now);
        var user = users.findByEmailIgnoreCase(normalized).orElse(null);
        if (user == null || !emailService.isEmailConfigured()) return;
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        session.setAttribute(PREFIX + "email", normalized);
        session.setAttribute(PREFIX + "hash", hash(code));
        session.setAttribute(PREFIX + "expires", now + 600);
        session.setAttribute(PREFIX + "attempts", 0);
        if (!emailService.sendPasswordResetCode(normalized, code)) clear(session);
    }

    @Transactional
    public boolean reset(String email, String code, String password, HttpSession session) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        Object expectedEmail = session.getAttribute(PREFIX + "email");
        Object expectedHash = session.getAttribute(PREFIX + "hash");
        Object expires = session.getAttribute(PREFIX + "expires");
        Object attempts = session.getAttribute(PREFIX + "attempts");
        long now = Instant.now().getEpochSecond();
        boolean valid = expectedEmail instanceof String savedEmail && savedEmail.equals(normalized)
                && expectedHash instanceof String savedHash && expires instanceof Long expiry && expiry >= now
                && !(attempts instanceof Integer count && count >= MAX_ATTEMPTS)
                && code != null && code.matches("\\d{6}")
                && MessageDigest.isEqual(hash(code).getBytes(StandardCharsets.US_ASCII),
                        ((String) expectedHash).getBytes(StandardCharsets.US_ASCII));
        if (!valid) {
            int count = attempts instanceof Integer old ? old + 1 : 1;
            session.setAttribute(PREFIX + "attempts", count);
            if (count >= MAX_ATTEMPTS || expires instanceof Long expiry && expiry < now) clear(session);
            return false;
        }
        if (password == null || password.length() < 10 || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("Mật khẩu mới cần dài ít nhất 10 ký tự và tối đa 72 byte UTF-8.");
        var user = users.findByEmailIgnoreCase(normalized).orElse(null);
        if (user == null) { clear(session); return false; }
        user.setPassword(passwordEncoder.encode(password));
        users.save(user);
        clear(session);
        return true;
    }

    private void clear(HttpSession session) {
        for (String key : new String[] {"email", "hash", "expires", "sent", "attempts"}) session.removeAttribute(PREFIX + key);
    }

    private String hash(String code) {
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
}
