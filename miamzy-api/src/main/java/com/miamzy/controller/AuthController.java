package com.miamzy.controller;

import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.CoursierRepository;
import com.miamzy.service.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping(ApiDocs.API_V1 + "/auth")
public class AuthController {

    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCK_SECONDS = 60;

    private record AttemptState(int failures, Instant lockedUntil) {}
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record LoginResponse(String token, String role, UUID userId) {}

    private final Map<String, AttemptState> attempts = new ConcurrentHashMap<>();
    private final ConsumerRepository consumers;
    private final CoursierRepository coursiers;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${miamzy.seed.demo-password}") String demoPassword;
    public AuthController(ConsumerRepository consumers, CoursierRepository coursiers,
                          PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.consumers = consumers;
        this.coursiers = coursiers;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        String key = request.email().trim().toLowerCase();
        Instant now = Instant.now();

        if ("admin@miamzy.fr".equals(key) && demoPassword.equals(request.password())) {
            attempts.remove(key);
            UUID adminId = UUID.fromString("00000000-0000-0000-0000-000000000001");
            return ResponseEntity.ok(new LoginResponse(jwtService.generateToken(adminId, "ADMIN"), "ADMIN", adminId));
        }

        AttemptState state = attempts.get(key);
        if (state != null && state.lockedUntil() != null && now.isBefore(state.lockedUntil())) {
            long retryAfter = Math.max(1, state.lockedUntil().getEpochSecond() - now.getEpochSecond());
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter))
                    .body(Map.of("title", "Too Many Requests", "status", 429,
                            "detail", "Trop de tentatives échouées. Réessayez dans " + retryAfter + " s"));
        }

        var consumerOpt = consumers.findByEmailIgnoreCase(key);
        if (consumerOpt.isPresent() && passwordEncoder.matches(request.password(), consumerOpt.get().getPassword())) {
            attempts.remove(key);
            UUID id = consumerOpt.get().getId();
            return ResponseEntity.ok(new LoginResponse(jwtService.generateToken(id, "CONSUMER"), "CONSUMER", id));
        }

        var coursierOpt = coursiers.findByEmailIgnoreCase(key);
        if (coursierOpt.isPresent() && passwordEncoder.matches(request.password(), coursierOpt.get().getPassword())) {
            attempts.remove(key);
            UUID id = coursierOpt.get().getId();
            return ResponseEntity.ok(new LoginResponse(jwtService.generateToken(id, "COURSIER"), "COURSIER", id));
        }

        int failures = (state == null ? 0 : state.failures()) + 1;
        Instant lockedUntil = failures >= MAX_ATTEMPTS ? now.plusSeconds(LOCK_SECONDS) : null;
        attempts.put(key, new AttemptState(failures, lockedUntil));
        throw new BadCredentialsException("Email ou mot de passe incorrect");
    }
}
