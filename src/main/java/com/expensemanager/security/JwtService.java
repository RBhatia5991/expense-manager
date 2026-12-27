package com.expensemanager.security;

import com.expensemanager.entity.AppUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

/**
 * Lightweight, dependency-free RFC 7519 HS256 JWT issuer and verifier.
 */
@Service
public class JwtService {

    private static final Base64.Encoder B64_URL_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_URL_DEC = Base64.getUrlDecoder();
    private static final String HEADER_B64 =
            B64_URL_ENC.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private final byte[] secretBytes;
    private final Duration tokenTtl;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public JwtService(
            @Value("${app.auth.jwt-secret}") String secret,
            @Value("${app.auth.jwt-ttl-days:30}") long ttlDays,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.tokenTtl = Duration.ofDays(ttlDays);
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public String issueToken(Long userId, AppUser.Role role) {
        Instant now = clock.instant();
        Instant exp = now.plus(tokenTtl);

        try {
            String payloadJson = objectMapper.writeValueAsString(Map.of(
                    "sub", String.valueOf(userId),
                    "role", role.name(),
                    "iat", now.getEpochSecond(),
                    "exp", exp.getEpochSecond()
            ));
            String payloadB64 = B64_URL_ENC.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
            String signingInput = HEADER_B64 + "." + payloadB64;
            String signatureB64 = B64_URL_ENC.encodeToString(hmacSha256(signingInput));
            return signingInput + "." + signatureB64;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to issue JWT", ex);
        }
    }

    public Optional<AuthenticatedUser> verifyToken(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return Optional.empty();
            }

            String signingInput = parts[0] + "." + parts[1];
            byte[] expectedSig = hmacSha256(signingInput);
            byte[] actualSig = B64_URL_DEC.decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                return Optional.empty();
            }

            byte[] payloadBytes = B64_URL_DEC.decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(payloadBytes, new TypeReference<>() {});

            long exp = ((Number) claims.get("exp")).longValue();
            if (clock.instant().getEpochSecond() >= exp) {
                return Optional.empty();
            }

            Long userId = Long.parseLong(String.valueOf(claims.get("sub")));
            AppUser.Role role = AppUser.Role.valueOf(String.valueOf(claims.get("role")));
            return Optional.of(new AuthenticatedUser(userId, role));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private byte[] hmacSha256(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secretBytes, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }
}
