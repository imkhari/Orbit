package com.orbit.security;

import com.fasterxml.jackson.databind.*;
import com.orbit.repository.*;
import com.orbit.service.PasswordResetCodeSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest
@ActiveProfiles("sqlite")
@AutoConfigureMockMvc
class AuthLifecycleIntegrationTest {
    static final Path DATABASE;
    static { try { DATABASE = Files.createTempFile("orbit-auth-lifecycle-", ".sqlite"); }
        catch (Exception e) { throw new IllegalStateException(e); } }
    @DynamicPropertySource static void configure(DynamicPropertyRegistry properties) {
        String postgres = System.getProperty("orbit.test.postgres-url");
        if (postgres != null) {
            properties.add("spring.datasource.url", () -> postgres);
            properties.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
            properties.add("spring.datasource.username", () -> "orbit_test");
            properties.add("spring.datasource.password", () -> "");
            properties.add("spring.datasource.hikari.maximum-pool-size", () -> 5);
            properties.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
            properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
            properties.add("spring.flyway.enabled", () -> true);
            properties.add("orbit.database.initialize-local-indexes", () -> false);
        } else {
        properties.add("spring.datasource.url", () -> "jdbc:sqlite:" + DATABASE + "?foreign_keys=on&busy_timeout=5000");
        }
        properties.add("orbit.google.client-id", () -> "");
        properties.add("orbit.auth.rate-limit-enabled", () -> false);
        properties.add("orbit.demo.seed", () -> false);
        properties.add("orbit.demo.anonymous", () -> false);
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired RefreshTokenRepository sessions;
    @Autowired PasswordResetTokenRepository resets;
    @Autowired UserRepository users;
    @Autowired FocusSessionRepository focusSessions;
    @Autowired StreakHistoryRepository streaks;
    @Autowired CalendarConnectionRepository calendars;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @MockBean PasswordResetCodeSender mail;
    record Account(String id, String email, String access, String refresh) {}
    Account account() throws Exception {
        String email = UUID.randomUUID() + "@test.example";
        assertThat(call("POST", "/register", null, Map.of("email", email, "password", "password123", "displayName", "Orbit Test")).getResponse().getStatus()).isEqualTo(201);
        var auth = data(call("POST", "/login", null, Map.of("email", email, "password", "password123")));
        return new Account(auth.path("user").path("id").asText(), email, auth.path("accessToken").asText(), auth.path("refreshToken").asText());
    }
    MvcResult call(String method, String path, String token, Object body) throws Exception {
        var request = request(org.springframework.http.HttpMethod.valueOf(method), "/api/v1/auth" + path).contentType("application/json");
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.content(json.writeValueAsBytes(body));
        return mvc.perform(request).andReturn();
    }
    JsonNode data(MvcResult result) throws Exception { return json.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).path("data"); }
    String code(Account account, String purpose) throws Exception {
        var capture = org.mockito.ArgumentCaptor.forClass(String.class);
        call("POST", purpose.equals("RESET_PASSWORD") ? "/forgot-password" : "/me/delete-code", account.access(), Map.of("email", account.email()));
        verify(mail).send(eq(account.email()), capture.capture(), eq(purpose));
        return capture.getValue();
    }
    @Test void rotationRejectsOldRefreshAndLogoutImmediatelyRevokesAccess() throws Exception {
        var account = account();
        var stored = sessions.findById(UUID.fromString(account.refresh().split("\\.")[0])).orElseThrow();
        assertThat(stored.getTokenHash()).hasSize(64).doesNotContain(account.refresh());
        var next = call("POST", "/refresh", null, Map.of("refreshToken", account.refresh()));
        assertThat(next.getResponse().getStatus()).isEqualTo(200);
        assertThat(call("POST", "/refresh", null, Map.of("refreshToken", account.refresh())).getResponse().getStatus()).isEqualTo(401);
        assertThat(call("POST", "/logout", data(next).path("accessToken").asText(), null).getResponse().getStatus()).isEqualTo(200);
        assertThat(call("GET", "/me", account.access(), null).getResponse().getStatus()).isEqualTo(401);
        assertThat(call("POST", "/refresh", null, Map.of("refreshToken", data(next).path("refreshToken").asText())).getResponse().getStatus()).isEqualTo(401);
    }
    @Test void disabledEmailRejectsResetAndDeletionWithoutReservingCodesOrChangingAccount() throws Exception {
        var account = account();
        doThrow(new com.orbit.exception.EmailUnavailableException()).when(mail).requireAvailable();
        for (String email : List.of(account.email(), "unknown@example.test")) {
            var result = call("POST", "/forgot-password", null, Map.of("email", email));
            assertThat(result.getResponse().getStatus()).isEqualTo(503);
            assertThat(data(result).path("code").asText()).isEqualTo("EMAIL_DELIVERY_UNAVAILABLE");
        }
        assertThat(call("POST", "/me/delete-code", account.access(), null).getResponse().getStatus()).isEqualTo(503);
        String code = "a".repeat(43);
        assertThat(call("POST", "/reset-password", null, Map.of("email", account.email(), "code", code,
            "password", "newpassword123")).getResponse().getStatus()).isEqualTo(503);
        assertThat(call("DELETE", "/me", account.access(), Map.of("code", code)).getResponse().getStatus()).isEqualTo(503);
        assertThat(resets.findById(UUID.fromString(account.id()))).isEmpty();
        verify(mail, never()).send(anyString(), anyString(), anyString());
        assertThat(call("GET", "/me", account.access(), null).getResponse().getStatus()).isEqualTo(200);
        assertThat(call("POST", "/login", null, Map.of("email", account.email(), "password", "password123"))
            .getResponse().getStatus()).isEqualTo(200);
    }
    @Test void concurrentRefreshHasOneWinner() throws Exception {
        var account = account();
        var pool = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            Callable<Integer> refresh = () -> { start.await(); return call("POST", "/refresh", null, Map.of("refreshToken", account.refresh())).getResponse().getStatus(); };
            var a = pool.submit(refresh); var b = pool.submit(refresh); start.countDown();
            assertThat(List.of(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS))).containsExactlyInAnyOrder(200, 401);
        } finally { pool.shutdownNow(); }
    }
    @Test void resetIsOneUseAndRevokesEverySession() throws Exception {
        var account = account();
        var secondDevice = data(call("POST", "/login", null, Map.of("email", account.email(), "password", "password123")));
        var other = account();
        String code = code(account, "RESET_PASSWORD");
        assertThat(resets.findById(UUID.fromString(account.id())).orElseThrow().getTokenHash()).isNotEqualTo(code);
        var body = Map.of("email", account.email(), "code", code, "password", "newpassword123");
        assertThat(call("POST", "/reset-password", null, body).getResponse().getStatus()).isEqualTo(200);
        assertThat(call("POST", "/reset-password", null, body).getResponse().getStatus()).isEqualTo(400);
        assertThat(call("GET", "/me", account.access(), null).getResponse().getStatus()).isEqualTo(401);
        assertThat(call("GET", "/me", secondDevice.path("accessToken").asText(), null).getResponse().getStatus()).isEqualTo(401);
        assertThat(call("POST", "/refresh", null, Map.of("refreshToken", secondDevice.path("refreshToken").asText())).getResponse().getStatus()).isEqualTo(401);
        assertThat(call("GET", "/me", other.access(), null).getResponse().getStatus()).isEqualTo(200);
        assertThat(call("POST", "/login", null, Map.of("email", account.email(), "password", "password123")).getResponse().getStatus()).isEqualTo(401);
        assertThat(call("POST", "/login", null, Map.of("email", account.email(), "password", "newpassword123")).getResponse().getStatus()).isEqualTo(200);
    }
    @Test void resetExpiresAndLimitsAttemptsAndResends() throws Exception {
        var account = account(); String code = code(account, "RESET_PASSWORD");
        call("POST", "/forgot-password", null, Map.of("email", account.email()));
        verify(mail, times(1)).send(eq(account.email()), anyString(), eq("RESET_PASSWORD"));
        for (int i=0; i<5; i++) assertThat(call("POST", "/reset-password", null,
            Map.of("email", account.email(), "code", "wrong", "password", "newpassword123")).getResponse().getStatus()).isEqualTo(400);
        assertThat(resets.findById(UUID.fromString(account.id())).orElseThrow().getAttempts()).isEqualTo(5);
        assertThat(call("POST", "/reset-password", null, Map.of("email", account.email(), "code", code, "password", "newpassword123")).getResponse().getStatus()).isEqualTo(400);
        var token = resets.findById(UUID.fromString(account.id())).orElseThrow();
        token.setAttempts(0); token.setExpiresAt(Instant.now().minusSeconds(1)); resets.save(token);
        assertThat(call("POST", "/reset-password", null, Map.of("email", account.email(), "code", code, "password", "newpassword123")).getResponse().getStatus()).isEqualTo(400);
    }
    @Test void changePasswordRequiresOldPasswordAndRevokesSessions() throws Exception {
        var account = account();
        assertThat(call("POST", "/change-password", account.access(), Map.of("currentPassword", "wrong", "password", "newpassword123")).getResponse().getStatus()).isEqualTo(400);
        assertThat(call("POST", "/change-password", account.access(), Map.of("currentPassword", "password123", "password", "newpassword123")).getResponse().getStatus()).isEqualTo(200);
        assertThat(call("GET", "/me", account.access(), null).getResponse().getStatus()).isEqualTo(401);
    }
    @Test void googleOnlyAccountCannotResetOrChangePasswordButCanDeleteWithEmailProof() throws Exception {
        var account = account(); var user = users.findById(UUID.fromString(account.id())).orElseThrow();
        user.setPasswordEnabled(false); user.setGoogleSubject("test-sub-" + user.getId()); users.save(user);
        call("POST", "/forgot-password", null, Map.of("email", account.email()));
        verify(mail, never()).send(eq(account.email()), anyString(), eq("RESET_PASSWORD"));
        assertThat(call("POST", "/change-password", account.access(), Map.of("currentPassword", "password123", "password", "newpassword123")).getResponse().getStatus()).isEqualTo(400);
        String code = code(account, "DELETE_ACCOUNT");
        assertThat(call("DELETE", "/me", account.access(), Map.of("code", code)).getResponse().getStatus()).isEqualTo(200);
    }
    @Test void deleteRequiresProofAndPreservesOtherAccount() throws Exception {
        var account = account(); var other = account();
        var task = data(mvc.perform(post("/api/v1/tasks").header("Authorization", "Bearer " + account.access())
            .header("Idempotency-Key", "delete-capture").contentType("application/json")
            .content("{\"title\":\"Task to delete\"}")).andReturn()).path("id").asText();
        mvc.perform(post("/api/v1/tasks/" + task + "/subtasks/bulk").header("Authorization", "Bearer " + account.access())
            .contentType("application/json").content("{\"subtasks\":[{\"title\":\"Small step\",\"estimatedMinutes\":3}]}"));
        mvc.perform(post("/api/v1/focus/sessions").header("Authorization", "Bearer " + account.access())
            .contentType("application/json").content(json.writeValueAsBytes(Map.of("taskId", task, "durationMinutes", 25, "isCompleted", true))));
        var connection = new com.orbit.entity.CalendarConnection();
        connection.setUserId(UUID.fromString(account.id())); connection.setGoogleSubject("test-owner");
        connection.setCalendarId("test-calendar"); connection.setEncryptedRefreshToken("test-placeholder");
        calendars.save(connection);
        assertThat(call("DELETE", "/me", account.access(), Map.of("code", "wrong")).getResponse().getStatus()).isEqualTo(400);
        String code = code(account, "DELETE_ACCOUNT");
        assertThat(call("DELETE", "/me", other.access(), Map.of("code", code)).getResponse().getStatus()).isEqualTo(400);
        assertThat(call("DELETE", "/me", account.access(), Map.of("code", code)).getResponse().getStatus()).isEqualTo(200);
        assertThat(users.findById(UUID.fromString(account.id()))).isEmpty();
        assertThat(calendars.findById(UUID.fromString(account.id()))).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from task_captures where owner_id = ?", Integer.class, account.id())).isZero();
        assertThat(call("GET", "/me", other.access(), null).getResponse().getStatus()).isEqualTo(200);
    }
    @Test void unknownEmailReceivesSameForgotResponse() throws Exception {
        var account = account();
        assertThat(call("POST", "/forgot-password", null, Map.of("email", account.email())).getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
            .contains("Nếu tài khoản hỗ trợ mật khẩu");
        assertThat(call("POST", "/forgot-password", null, Map.of("email", "missing@test.example")).getResponse().getStatus()).isEqualTo(200);
    }

    MvcResult focus(Account account, String key, Instant start, Instant end) throws Exception {
        return mvc.perform(post("/api/v1/focus/sessions").header("Authorization", "Bearer " + account.access())
            .header("Idempotency-Key", key).contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("durationMinutes", 25, "isCompleted", true,
                "clientSessionKey", key, "startedAt", start.toString(), "completedAt", end.toString(), "timezone", "UTC")))).andReturn();
    }
    @Test void concurrentFocusRetriesAwardOnceAndUseActualCompletionDate() throws Exception {
        var account = account(); String key = "retry-" + UUID.randomUUID();
        var completed = Instant.now().minusSeconds(86400).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        int before = streaks.findByUserId(UUID.fromString(account.id())).orElseThrow().getTotalXp();
        var pool = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            Callable<MvcResult> send = () -> { start.await(); return focus(account, key, completed.minusSeconds(1500), completed); };
            var a = pool.submit(send); var b = pool.submit(send); start.countDown();
            var first = a.get(10, TimeUnit.SECONDS); var second = b.get(10, TimeUnit.SECONDS);
            assertThat(first.getResponse().getStatus()).isEqualTo(201);
            assertThat(second.getResponse().getStatus()).isEqualTo(201);
            assertThat(data(first).path("id").asText()).isEqualTo(data(second).path("id").asText());
        } finally { pool.shutdownNow(); }
        var stored = focusSessions.findByUserIdOrderByCreatedAtDesc(UUID.fromString(account.id()));
        assertThat(stored).hasSize(1);
        assertThat(stored.get(0).getCompletedAt()).isEqualTo(completed);
        var streak = streaks.findByUserId(UUID.fromString(account.id())).orElseThrow();
        assertThat(streak.getTotalXp()).isEqualTo(before + 15);
        assertThat(streak.getLastActiveDate()).isEqualTo(completed.atZone(java.time.ZoneOffset.UTC).toLocalDate());
    }
    @Test void implausibleCompletionTimestampsAreRejected() throws Exception {
        var account = account(); var now = Instant.now();
        assertThat(focus(account, "future", now, now.plusSeconds(7200)).getResponse().getStatus()).isEqualTo(400);
        assertThat(focus(account, "too-fast", now.minusSeconds(5), now).getResponse().getStatus()).isEqualTo(400);
        assertThat(focus(account, "too-old", now.minusSeconds(10 * 86400L), now.minusSeconds(9 * 86400L)).getResponse().getStatus()).isEqualTo(400);
        assertThat(focusSessions.findByUserIdOrderByCreatedAtDesc(UUID.fromString(account.id()))).isEmpty();
    }
    @Test void concurrentStartKeepsOneDoingTask() throws Exception {
        var account = account();
        List<String> ids = new ArrayList<>();
        for (int i=0; i<2; i++) {
            var response = mvc.perform(post("/api/v1/tasks").header("Authorization", "Bearer " + account.access())
                .contentType("application/json").content("{\"title\":\"Concurrent task\"}")).andReturn();
            assertThat(response.getResponse().getStatus()).isEqualTo(201);
            ids.add(data(response).path("id").asText());
        }
        var pool = Executors.newFixedThreadPool(2);
        try {
            var latch = new CountDownLatch(1);
            List<Future<Integer>> pending = new ArrayList<>();
            for (String id : ids) pending.add(pool.submit(() -> {
                latch.await();
                return mvc.perform(patch("/api/v1/tasks/" + id + "/status").header("Authorization", "Bearer " + account.access())
                    .contentType("application/json").content("{\"status\":\"DOING\"}")).andReturn().getResponse().getStatus();
            }));
            latch.countDown();
            assertThat(List.of(pending.get(0).get(10, TimeUnit.SECONDS), pending.get(1).get(10, TimeUnit.SECONDS)))
                .containsExactlyInAnyOrder(200, 409);
        } finally { pool.shutdownNow(); }
    }
}
