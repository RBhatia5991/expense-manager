package com.expensemanager.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Verifies Google (Gmail) and Apple ID tokens in production using official public endpoints/JWKS.
 * In `local` profile (`app.auth.dev-mode=true`), also supports local test payloads so you can
 * exercise multi-user registration before configuring live Google/Apple credentials.
 */
@Component
public class OAuthTokenVerifier {

    public record VerifiedIdentity(
            String subject,
            String email,
            String displayName
    ) {
    }

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Set<String> allowedGoogleClientIds;
    private final String appleClientId;
    private final boolean devMode;

    public OAuthTokenVerifier(
            ObjectMapper objectMapper,
            @Value("${app.auth.google-client-ids:}") String googleClientIdsCsv,
            @Value("${app.auth.apple-client-id:com.expensemanager.app}") String appleClientId,
            @Value("${app.auth.dev-mode:false}") boolean devMode
    ) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.allowedGoogleClientIds = Arrays.stream(googleClientIdsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(java.util.stream.Collectors.toSet());
        this.appleClientId = appleClientId;
        this.devMode = devMode;
    }

    public VerifiedIdentity verifyGoogle(String idToken, String fallbackEmail, String fallbackName) {
        if (devMode && (idToken == null || idToken.isBlank() || idToken.startsWith("dev-google:"))) {
            String email = normalizeEmail(
                    fallbackEmail != null && !fallbackEmail.isBlank()
                            ? fallbackEmail
                            : (idToken != null && idToken.startsWith("dev-google:") ? idToken.substring("dev-google:".length()) : null)
            );
            if (email == null) {
                throw new IllegalArgumentException("Email is required for local Google test sign-in");
            }
            String name = (fallbackName != null && !fallbackName.isBlank()) ? fallbackName.trim() : email.split("@")[0];
            return new VerifiedIdentity("google:" + email, email, name);
        }

        if (idToken == null || idToken.isBlank()) {
            throw new IllegalArgumentException("Google idToken is required");
        }

        try {
            String url = "https://oauth2.googleapis.com/tokeninfo?id_token="
                    + URLEncoder.encode(idToken, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().timeout(Duration.ofSeconds(5)).build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                throw new IllegalArgumentException("Invalid Google ID token");
            }

            Map<String, Object> claims = objectMapper.readValue(resp.body(), new TypeReference<>() {});
            String aud = String.valueOf(claims.getOrDefault("aud", ""));
            if (!allowedGoogleClientIds.isEmpty() && !allowedGoogleClientIds.contains(aud)) {
                throw new IllegalArgumentException("Google token audience mismatch");
            }
            String sub = String.valueOf(claims.getOrDefault("sub", ""));
            String email = normalizeEmail(claims.get("email") != null ? String.valueOf(claims.get("email")) : fallbackEmail);
            String name = claims.get("name") != null ? String.valueOf(claims.get("name")) : fallbackName;
            if (sub.isBlank()) {
                throw new IllegalArgumentException("Google token missing subject");
            }
            return new VerifiedIdentity(sub, email, name);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Failed to verify Google ID token: " + ex.getMessage());
        }
    }

    public VerifiedIdentity verifyApple(String identityToken, String fallbackEmail, String fallbackName) {
        if (devMode && (identityToken == null || identityToken.isBlank() || identityToken.startsWith("dev-apple:"))) {
            String email = normalizeEmail(
                    fallbackEmail != null && !fallbackEmail.isBlank()
                            ? fallbackEmail
                            : (identityToken != null && identityToken.startsWith("dev-apple:") ? identityToken.substring("dev-apple:".length()) : null)
            );
            if (email == null) {
                throw new IllegalArgumentException("Email is required for local Apple test sign-in");
            }
            String name = (fallbackName != null && !fallbackName.isBlank()) ? fallbackName.trim() : email.split("@")[0];
            return new VerifiedIdentity("apple:" + email, email, name);
        }

        if (identityToken == null || identityToken.isBlank()) {
            throw new IllegalArgumentException("Apple identityToken is required");
        }

        try {
            String[] parts = identityToken.split("\\.");
            if (parts.length != 3) {
                throw new IllegalArgumentException("Malformed Apple identity token");
            }
            Base64.Decoder dec = Base64.getUrlDecoder();
            Map<String, Object> header = objectMapper.readValue(dec.decode(parts[0]), new TypeReference<>() {});
            Map<String, Object> payload = objectMapper.readValue(dec.decode(parts[1]), new TypeReference<>() {});
            String kid = String.valueOf(header.getOrDefault("kid", ""));

            // Verify RSA signature against Apple's official JWKS keys
            PublicKey key = fetchApplePublicKey(kid);
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(key);
            sig.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8));
            if (!sig.verify(dec.decode(parts[2]))) {
                throw new IllegalArgumentException("Invalid Apple token signature");
            }

            if (!"https://appleid.apple.com".equals(payload.get("iss"))) {
                throw new IllegalArgumentException("Invalid Apple token issuer");
            }
            if (appleClientId != null && !appleClientId.isBlank() && !appleClientId.equals(payload.get("aud"))) {
                throw new IllegalArgumentException("Apple token audience mismatch");
            }
            long exp = ((Number) payload.get("exp")).longValue();
            if (Instant.now().getEpochSecond() >= exp) {
                throw new IllegalArgumentException("Apple identity token expired");
            }

            String sub = String.valueOf(payload.getOrDefault("sub", ""));
            String email = normalizeEmail(payload.get("email") != null ? String.valueOf(payload.get("email")) : fallbackEmail);
            return new VerifiedIdentity(sub, email, fallbackName);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Failed to verify Apple identity token: " + ex.getMessage());
        }
    }

    private PublicKey fetchApplePublicKey(String kid) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://appleid.apple.com/auth/keys"))
                .GET()
                .timeout(Duration.ofSeconds(5))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        Map<String, Object> jwks = objectMapper.readValue(resp.body(), new TypeReference<>() {});
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> keys = (List<Map<String, Object>>) jwks.get("keys");
        for (Map<String, Object> k : keys) {
            if (kid.equals(k.get("kid"))) {
                BigInteger n = new BigInteger(1, Base64.getUrlDecoder().decode(String.valueOf(k.get("n"))));
                BigInteger e = new BigInteger(1, Base64.getUrlDecoder().decode(String.valueOf(k.get("e"))));
                return KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(n, e));
            }
        }
        throw new IllegalArgumentException("Matching Apple JWKS key not found");
    }

    private String normalizeEmail(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        return trimmed.isEmpty() ? null : trimmed;
    }
}
