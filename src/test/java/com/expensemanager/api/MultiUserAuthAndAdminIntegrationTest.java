package com.expensemanager.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MultiUserAuthAndAdminIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void enforcesUserIsolationRbacAndAdminTelemetry() throws Exception {
        // 1. Unauthenticated requests to financial endpoints must be rejected with 401
        mockMvc.perform(get("/api/today"))
                .andExpect(status().isUnauthorized());

        // 2. Record anonymous iOS & Android app install pings (before sign-in)
        mockMvc.perform(post("/api/telemetry/install")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceInstallId":"dev-ios-001","platform":"IOS","appVersion":"1.0.0"}
                                """))
                .andExpect(status().isAccepted());

        mockMvc.perform(post("/api/telemetry/install")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceInstallId":"dev-android-001","platform":"ANDROID","appVersion":"1.0.0"}
                                """))
                .andExpect(status().isAccepted());

        // 3. Register User A via Google (iOS)
        String userAResp = mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "idToken":"dev-google:alice@gmail.com",
                                  "email":"alice@gmail.com",
                                  "displayName":"Alice",
                                  "platform":"IOS",
                                  "appVersion":"1.0.0",
                                  "deviceInstallId":"dev-ios-001"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn().getResponse().getContentAsString();
        String tokenA = objectMapper.readTree(userAResp).get("accessToken").asText();

        // 4. Register User B via Phone OTP (Android)
        String otpResp = mockMvc.perform(post("/api/auth/phone/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNumber":"+919811112222"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String devOtp = objectMapper.readTree(otpResp).get("devOtp").asText();
        assertThat(devOtp).hasSize(6);

        String userBResp = mockMvc.perform(post("/api/auth/phone/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneNumber":"+919811112222",
                                  "otp":"%s",
                                  "displayName":"Bob",
                                  "platform":"ANDROID",
                                  "appVersion":"1.0.0",
                                  "deviceInstallId":"dev-android-001"
                                }
                                """.formatted(devOtp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn().getResponse().getContentAsString();
        String tokenB = objectMapper.readTree(userBResp).get("accessToken").asText();

        // 5. Verify strict per-user isolation: User A sets ₹30,000 and spends ₹500; User B sees ₹0 spent
        mockMvc.perform(put("/api/budget")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"monthlyBudgetPaise":3000000}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idempotencyKey":"alice-pay-1","amountPaise":50000,"source":"MANUAL","merchant":"Cafe"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.today.spentPaise").value(50000));

        mockMvc.perform(get("/api/today")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.budgetConfigured").value(false))
                .andExpect(jsonPath("$.spentPaise").value(0));

        // 6. Normal USER must get 403 Forbidden on Admin APIs
        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        // 7. Report a client error from User B's Android device
        String errResp = mockMvc.perform(post("/api/telemetry/errors")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "platform":"ANDROID",
                                  "appVersion":"1.0.0",
                                  "screen":"TodayScreen",
                                  "severity":"ERROR",
                                  "errorMessage":"Simulated network timeout"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long errorId = objectMapper.readTree(errResp).get("id").asLong();

        // 8. Owner signs in with configured admin email -> gets ADMIN role and accesses Admin Dashboard
        String adminResp = mockMvc.perform(post("/api/auth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "idToken":"dev-apple:admin@expensemanager.local",
                                  "email":"admin@expensemanager.local",
                                  "displayName":"Owner",
                                  "platform":"IOS",
                                  "appVersion":"1.0.0"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn().getResponse().getContentAsString();
        String adminToken = objectMapper.readTree(adminResp).get("accessToken").asText();

        String overviewJson = mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode overview = objectMapper.readTree(overviewJson);
        assertThat(overview.get("installs").get("ios").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(overview.get("installs").get("android").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(overview.get("enrolledUsers").get("ios").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(overview.get("enrolledUsers").get("android").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(overview.get("unresolvedErrors").asLong()).isGreaterThanOrEqualTo(1);

        // 9. Admin resolves the error log
        mockMvc.perform(patch("/api/admin/errors/" + errorId + "/resolve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolved").value(true));

        // 10. Category auto-classification & user-trained merchant memory learning
        String ramuResp1 = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idempotencyKey":"alice-ramu-1","amountPaise":5000,"source":"SMS","merchant":"RAMU TRADERS"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.payment.category").value("MISCELLANEOUS"))
                .andReturn().getResponse().getContentAsString();
        long ramuPaymentId = objectMapper.readTree(ramuResp1).get("payment").get("id").asLong();

        // User teaches the app that RAMU TRADERS is their local Paan Shop
        mockMvc.perform(patch("/api/payments/" + ramuPaymentId + "/category")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"PAAN_SHOP","rememberForMerchant":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryTotals[?(@.category=='PAAN_SHOP')].totalPaise").value(5000));

        // Next payment to RAMU TRADERS auto-classifies as PAAN_SHOP!
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idempotencyKey":"alice-ramu-2","amountPaise":3000,"source":"SMS","merchant":"RAMU TRADERS"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.payment.category").value("PAAN_SHOP"))
                .andExpect(jsonPath("$.today.categoryTotals[?(@.category=='PAAN_SHOP')].totalPaise").value(8000));
    }
}
