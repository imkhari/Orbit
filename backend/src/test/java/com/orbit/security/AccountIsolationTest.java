package com.orbit.security;

import com.orbit.service.GoogleClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpMethod.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("sqlite")
@AutoConfigureMockMvc
class AccountIsolationTest {
    private static final Path DATABASE = testDatabase();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @org.springframework.boot.test.mock.mockito.MockBean
    private GoogleClient google;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        String postgres = System.getProperty("orbit.test.postgres-url");
        if (postgres != null) {
            registry.add("spring.datasource.url", () -> postgres);
            registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
            registry.add("spring.datasource.username", () -> "orbit_test");
            registry.add("spring.datasource.password", () -> "");
            registry.add("spring.datasource.hikari.maximum-pool-size", () -> 5);
            registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
            registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
            registry.add("spring.flyway.enabled", () -> true);
            registry.add("orbit.database.initialize-local-indexes", () -> false);
        } else {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + DATABASE + "?foreign_keys=on&busy_timeout=5000");
        }
        registry.add("orbit.auth.rate-limit-enabled", () -> false);
        registry.add("orbit.demo.seed", () -> false);
        registry.add("orbit.demo.anonymous", () -> false);
        registry.add("orbit.ai.gemini.api-key", () -> "demo_key");
        registry.add("orbit.jwt.secret", () -> "");
        registry.add("orbit.jwt.access-token-expiration-ms", () -> 300_000);
    }

    private static Path testDatabase() {
        try {
            Path database = Files.createTempFile("orbit-account-", ".sqlite");
            database.toFile().deleteOnExit();
            return database;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot create test database", error);
        }
    }

    @Test
    void privateResourcesAreScopedToTheAuthenticatedAccount() throws Exception {
        call(GET, "/tasks", null, null).andExpect(status().isUnauthorized());
        call(GET, "/auth/me", null, null).andExpect(status().isUnauthorized());

        Account first = register("first");
        Account second = register("second");
        String firstBoard = data(call(GET, "/boards", first.access(), null), 200).get(0).get("id").asText();
        String secondBoard = data(call(GET, "/boards", second.access(), null), 200).get(0).get("id").asText();
        String firstTask = addTask(first, firstBoard, second.id());
        String secondTask = addTask(second, secondBoard, first.id());
        String path = "/tasks/" + firstTask;

        call(GET, "/tasks", second.access(), null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(1))
            .andExpect(jsonPath("$.data[0].id").value(secondTask));
        call(GET, "/tasks?boardId=" + firstBoard, second.access(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        call(GET, "/tasks/prioritized?status=BACKLOG", second.access(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(secondTask));
        call(POST, "/tasks/rescue", second.access(), Map.of("currentEnergy", "LOW"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.task.id").value(secondTask));

        String subtask = data(call(POST, path + "/subtasks/bulk", first.access(), Map.of(
                "subtasks", new Object[]{Map.of("title", "Mở tài liệu", "estimatedMinutes", 3)})), 201)
            .get("subtasks").get(0).get("id").asText();

        call(GET, path, second.access(), null).andExpect(status().isNotFound());
        call(DELETE, path, second.access(), null).andExpect(status().isNotFound());
        call(PUT, path, second.access(), Map.of("title", "Việc khác")).andExpect(status().isNotFound());
        call(PATCH, path + "/status", second.access(), Map.of("status", "DOING")).andExpect(status().isNotFound());
        call(POST, path + "/ai-decompose", second.access(), null).andExpect(status().isNotFound());
        call(GET, path + "/subtasks", second.access(), null).andExpect(status().isNotFound());
        call(POST, path + "/subtasks/bulk", second.access(), Map.of("subtasks", new Object[]{}))
            .andExpect(status().isNotFound());
        call(PATCH, "/tasks/" + secondTask + "/subtasks/" + subtask + "/toggle", second.access(), null)
            .andExpect(status().isNotFound());
        call(PATCH, path + "/subtasks/" + subtask + "/toggle", first.access(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.isCompleted").value(true));

        call(GET, "/boards/" + firstBoard, second.access(), null).andExpect(status().isNotFound());
        call(POST, "/tasks", second.access(), Map.of("title", "Việc mới", "boardId", firstBoard))
            .andExpect(status().isNotFound());
        call(PUT, "/tasks/" + secondTask, second.access(), Map.of("boardId", firstBoard))
            .andExpect(status().isNotFound());
        call(POST, "/focus/sessions", second.access(), Map.of("taskId", firstTask, "durationMinutes", 25))
            .andExpect(status().isNotFound());

        call(GET, "/users/me/streak?userId=" + first.id(), second.access(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.userId").value(second.id()));
        call(POST, "/focus/sessions?userId=" + first.id(), second.access(), Map.of(
            "taskId", secondTask, "durationMinutes", 3)).andExpect(status().isCreated());
        call(GET, "/focus/sessions/today?userId=" + second.id(), first.access(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void archivedBoardMetadataCanBeRequestedByItsOwner() throws Exception {
        Account owner = register("archive-owner");
        Account other = register("archive-other");
        String board = data(call(GET, "/boards", owner.access(), null), 200).get(0).get("id").asText();
        call(PATCH, "/boards/" + board + "/archive", owner.access(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.isArchived").value(true));
        call(GET, "/boards", owner.access(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data[?(@.id == '%s')].id", board).isEmpty());
        call(GET, "/boards?includeArchived=true", owner.access(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data[?(@.id == '%s')].isArchived", board)
                .value(org.hamcrest.Matchers.contains(true)));
        call(GET, "/boards?includeArchived=true", other.access(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data[?(@.id == '%s')].id", board).isEmpty());
    }

    @Test
    void concurrentCaptureReplayReturnsOneTaskAndKeepsKeysPrivate() throws Exception {
        Account first = register("capture-first");
        Account second = register("capture-second");
        String key = "capture-" + UUID.randomUUID();
        var executor = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            var a = executor.submit(() -> { start.await(); return capture(first, key, 201); });
            var b = executor.submit(() -> { start.await(); return capture(first, key, 201); });
            start.countDown();
            assertThat(a.get(15, TimeUnit.SECONDS)).isEqualTo(b.get(15, TimeUnit.SECONDS));
            assertThat(capture(second, key, 201)).isNotEqualTo(a.get());
            call(GET, "/tasks", first.access(), null).andExpect(jsonPath("$.data.length()").value(1));
            assertThat(capture(first, key + "-another", 201)).isNotEqualTo(a.get());
            call(GET, "/tasks", first.access(), null).andExpect(jsonPath("$.data.length()").value(2));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void cancellationFencesLateCaptureAndDeletionCannotResurrectIt() throws Exception {
        Account owner = register("capture-owner");
        Account other = register("capture-other");
        String early = "early-" + UUID.randomUUID();
        call(DELETE, "/tasks/captures/" + early, owner.access(), null).andExpect(status().isNoContent());
        capture(owner, early, 410);
        capture(other, early, 201);

        String sent = "sent-" + UUID.randomUUID();
        String id = capture(owner, sent, 201);
        call(DELETE, "/tasks/captures/" + sent, other.access(), null).andExpect(status().isNoContent());
        assertThat(capture(owner, sent, 201)).isEqualTo(id);
        call(DELETE, "/tasks/captures/" + sent, owner.access(), null).andExpect(status().isNoContent());
        call(DELETE, "/tasks/captures/" + sent, owner.access(), null).andExpect(status().isNoContent());
        capture(owner, sent, 410);
        call(GET, "/tasks", owner.access(), null).andExpect(jsonPath("$.data").isEmpty());

        String regular = "regular-" + UUID.randomUUID();
        String regularId = capture(owner, regular, 201);
        call(DELETE, "/tasks/" + regularId, owner.access(), null).andExpect(status().isOk());
        capture(owner, regular, 410);
    }

    private String capture(Account account, String key, int expected) throws Exception {
        var action = mvc.perform(request(POST, "/api/v1/tasks")
            .header("Authorization", "Bearer " + account.access()).header("Idempotency-Key", key)
            .contentType("application/json").content(json.writeValueAsBytes(Map.of("title", "Việc có thể gửi lại"))));
        if (expected != 201) {
            action.andExpect(status().is(expected));
            return null;
        }
        JsonNode result = data(action, expected);
        assertThat(result.get("captureKey").asText()).isEqualTo(key);
        return result.get("id").asText();
    }

    @Test
    void refreshTokensAndAccessTokensHaveDistinctPurposes() throws Exception {
        Account account = register("session");
        call(GET, "/tasks", account.refresh(), null).andExpect(status().isUnauthorized());
        call(POST, "/auth/refresh", null, Map.of("refreshToken", account.access()))
            .andExpect(status().isUnauthorized());

        JsonNode response = data(call(POST, "/auth/refresh", null, Map.of("refreshToken", account.refresh())), 200);
        assertThat(response.get("user").get("id").asText()).isEqualTo(account.id());
        call(GET, "/auth/me", response.get("accessToken").asText(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(account.id()));
    }

    @Test
    void googleLoginRequiresTheOneTimeTicketAndKeepsTheSameOrbitAccount() throws Exception {
        stubGoogle(false);
        var first = startGoogle("/google/sign-in/start", null);
        String ticket = first.path("ticket").asText();
        call(POST, "/google/sign-in/finish", null, Map.of("ticket", ticket))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.pending").value(true));
        call(POST, "/google/sign-in/finish", null, Map.of("ticket", "A".repeat(43))).andExpect(status().isBadRequest());
        googleCallback(first);
        var loggedIn = data(call(POST, "/google/sign-in/finish", null, Map.of("ticket", ticket)), 200).path("auth");
        String id = loggedIn.path("user").path("id").asText();
        assertThat(id).isNotBlank();
        call(GET, "/auth/me", loggedIn.path("accessToken").asText(), null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id));
        call(POST, "/google/sign-in/finish", null, Map.of("ticket", ticket)).andExpect(status().isBadRequest());

        var again = startGoogle("/google/sign-in/start", null);
        googleCallback(again);
        call(POST, "/google/sign-in/finish", null, Map.of("ticket", again.path("ticket").asText()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.auth.user.id").value(id));
    }

    @Test
    void googleCannotTakeOverAnExistingEmailAccountWithoutExplicitLinking() throws Exception {
        stubGoogle(false);
        Account account = register("link");
        String email = data(call(GET, "/auth/me", account.access(), null), 200).path("email").asText();
        when(google.profile("external")).thenReturn(json.valueToTree(Map.of("sub", "new-sub",
            "email", email, "email_verified", true)));
        var signIn = startGoogle("/google/sign-in/start", null);
        googleCallback(signIn);
        call(POST, "/google/sign-in/finish", null, Map.of("ticket", signIn.path("ticket").asText()))
            .andExpect(status().isBadRequest());

        call(POST, "/google/link/start", null, null).andExpect(status().isUnauthorized());
        var link = startGoogle("/google/link/start", account.access());
        googleCallback(link);
        call(POST, "/google/account/finish", account.access(), Map.of("ticket", link.path("ticket").asText()))
            .andExpect(status().isOk());

        var again = startGoogle("/google/sign-in/start", null);
        googleCallback(again);
        call(POST, "/google/sign-in/finish", null, Map.of("ticket", again.path("ticket").asText()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.auth.user.id").value(account.id()));
    }

    @Test
    void calendarConsentIsAccountBoundAndDeadlineMovesInBothDirections() throws Exception {
        stubGoogle(true);
        Account owner = register("calendar");
        Account other = register("no-calendar");
        var flow = startGoogle("/google/calendar/start", owner.access());
        googleCallback(flow);
        var ticket = Map.of("ticket", flow.path("ticket").asText());
        call(POST, "/google/account/finish", other.access(), ticket).andExpect(status().isBadRequest());
        call(POST, "/google/account/finish", owner.access(), ticket).andExpect(status().isOk());
        call(GET, "/google/calendar", other.access(), null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.connected").value(false));
        call(GET, "/google/calendar", null, null).andExpect(status().isUnauthorized());

        String taskId = data(call(POST, "/tasks", owner.access(), Map.of("title", "Ôn TOPIK")), 201).path("id").asText();
        String path = "/tasks/" + taskId;
        String eventId = "orbit" + taskId.replace("-", "");
        String local = "2026-12-04T07:30:00Z";
        String remote = "2026-12-04T08:30:00Z";
        call(PUT, path, owner.access(), Map.of("deadline", local, "estimatedMinutes", 20)).andExpect(status().isOk());
        when(google.events("refreshed", "orbit-calendar", null)).thenReturn(json.readTree("{\"items\":[]}"));
        call(POST, "/google/calendar/sync", owner.access(), null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.lastSyncedAt").exists());
        verify(google).writeEvent(eq("refreshed"), eq("orbit-calendar"), eq(eventId), isNull(), argThat(event ->
            Map.of("dateTime", local).equals(event.get("end"))
                && Map.of("dateTime", "2026-12-04T07:10:00Z").equals(event.get("start"))));

        var props = Map.of("private", Map.of("orbitOwner", owner.id(), "orbitTask", taskId, "orbitDeadline", local));
        var event = Map.of("id", eventId, "etag", "\"v2\"", "updated", "2026-12-01T14:00:00Z",
            "summary", "Ôn TOPIK", "start", Map.of("dateTime", "2026-12-04T08:10:00Z"), "end",
            Map.of("dateTime", remote), "extendedProperties", props);
        when(google.events("refreshed", "orbit-calendar", null)).thenReturn(json.valueToTree(Map.of("items", java.util.List.of(event))));
        call(POST, "/google/calendar/sync", owner.access(), null).andExpect(status().isOk());
        call(GET, path, owner.access(), null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.deadline").value(remote)).andExpect(jsonPath("$.data.status").value("BACKLOG"));
        verify(google).writeEvent(eq("refreshed"), eq("orbit-calendar"), eq(eventId), eq("\"v2\""), argThat(body ->
            Map.of("dateTime", remote).equals(body.get("end"))));
        call(PUT, path, owner.access(), Map.of("clearDeadline", true)).andExpect(status().isOk());
        call(POST, "/google/calendar/sync", owner.access(), null).andExpect(status().isOk());
        verify(google).deleteEvent("refreshed", "orbit-calendar", eventId, "\"v2\"");

        call(DELETE, "/google/calendar", owner.access(), null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.connected").value(false));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {400, 401, 403, 404})
    void calendarProviderAccessFailureRequiresNewConsentBeforeRetry(int providerStatus) throws Exception {
        stubGoogle(true);
        Account owner = register("calendar-reconnect");
        var flow = startGoogle("/google/calendar/start", owner.access());
        googleCallback(flow);
        call(POST, "/google/account/finish", owner.access(), Map.of("ticket", flow.path("ticket").asText()))
            .andExpect(status().isOk());

        var failure = org.springframework.web.client.HttpClientErrorException.create(
            org.springframework.http.HttpStatus.valueOf(providerStatus), "Provider access unavailable",
            org.springframework.http.HttpHeaders.EMPTY,
            "{\"error\":\"invalid_grant\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
            java.nio.charset.StandardCharsets.UTF_8);
        when(google.refresh("renew")).thenThrow(failure);
        call(POST, "/google/calendar/sync", owner.access(), null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.requiresReconnect").value(true));
        call(GET, "/google/calendar", owner.access(), null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.requiresReconnect").value(true));
        clearInvocations(google);
        call(POST, "/google/calendar/sync", owner.access(), null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.requiresReconnect").value(true));
        verify(google, never()).refresh(anyString());

        doReturn(json.valueToTree(Map.of("access_token", "refreshed"))).when(google).refresh("renew");
        when(google.events("refreshed", "orbit-calendar", null)).thenReturn(json.readTree("{\"items\":[]}"));
        var reconnect = startGoogle("/google/calendar/start", owner.access());
        googleCallback(reconnect);
        call(POST, "/google/account/finish", owner.access(), Map.of("ticket", reconnect.path("ticket").asText()))
            .andExpect(status().isOk());
        call(POST, "/google/calendar/sync", owner.access(), null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.connected").value(true))
            .andExpect(jsonPath("$.data.requiresReconnect").value(false))
            .andExpect(jsonPath("$.data.lastSyncedAt").exists());
    }

    @Test
    void concurrentBoardCreationRespectsFiveActiveBoardLimit() throws Exception {
        Account owner = register("board-limit");
        assertThat(data(call(GET, "/boards", owner.access(), null), 200).size()).isEqualTo(3);
        call(POST, "/boards", owner.access(), Map.of("title", "Board 4")).andExpect(status().isCreated());

        var pool = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            var first = pool.submit(() -> {
                start.await();
                return call(POST, "/boards", owner.access(), Map.of("title", "Board 5A"))
                    .andReturn().getResponse().getStatus();
            });
            var second = pool.submit(() -> {
                start.await();
                return call(POST, "/boards", owner.access(), Map.of("title", "Board 5B"))
                    .andReturn().getResponse().getStatus();
            });
            start.countDown();
            assertThat(java.util.List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                .containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }

        assertThat(data(call(GET, "/boards", owner.access(), null), 200).size()).isEqualTo(5);
    }

    private void stubGoogle(boolean calendar) throws Exception {
        when(google.ready(calendar)).thenReturn(true);
        when(google.authorizationUrl(anyString(), anyString(), eq(calendar))).thenAnswer(call ->
            "https://accounts.google.com/auth?state=" + call.getArgument(0));
        when(google.exchange(eq("test-code"), anyString())).thenReturn(json.valueToTree(Map.of("access_token", "external",
            "refresh_token", "renew", "scope", GoogleClient.CALENDAR_SCOPE)));
        when(google.profile("external")).thenReturn(json.valueToTree(Map.of("sub", "test-google-sub",
            "email", "google-test@example.com", "email_verified", true, "name", "Google Test")));
        when(google.createCalendar("external")).thenReturn("orbit-calendar");
        when(google.encrypt("renew")).thenReturn("encrypted");
        when(google.decrypt("encrypted")).thenReturn("renew");
        when(google.refresh("renew")).thenReturn(json.valueToTree(Map.of("access_token", "refreshed")));
    }

    private JsonNode startGoogle(String path, String access) throws Exception {
        return data(call(POST, path, access, null), 200);
    }

    private void googleCallback(JsonNode flow) throws Exception {
        String state = flow.path("authorizationUrl").asText().split("state=")[1];
        mvc.perform(request(GET, "/api/v1/google/callback").param("state", state).param("code", "test-code"))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(header().string("Referrer-Policy", "no-referrer"))
            .andExpect(header().string("Content-Security-Policy", "default-src 'none'"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"orbitadhd://google-return\"")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("test-code"))))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(state))));
    }

    private record Account(String id, String access, String refresh) {
    }

    private Account register(String name) throws Exception {
        String email = name + "-" + UUID.randomUUID() + "@example.com";
        String password = "Orbit-test-only-2026!";
        var credentials = Map.of("email", email, "password", password, "displayName", name);
        JsonNode profile = data(call(POST, "/auth/register", null, credentials)
            .andExpect(jsonPath("$.data.accessToken").doesNotExist())
            .andExpect(jsonPath("$.data.refreshToken").doesNotExist()), 201);
        call(POST, "/auth/register", null, credentials).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Email này đã có tài khoản. Bạn có thể đăng nhập bằng email này."));
        JsonNode session = data(call(POST, "/auth/login", null, Map.of("email", email, "password", password)), 200);
        assertThat(session.get("user").get("id")).isEqualTo(profile.get("id"));
        return new Account(profile.get("id").asText(), session.get("accessToken").asText(),
            session.get("refreshToken").asText());
    }

    private String addTask(Account account, String boardId, String suppliedUserId) throws Exception {
        JsonNode task = data(call(POST, "/tasks", account.access(), Map.of("title", "Việc riêng",
            "boardId", boardId, "userId", suppliedUserId)), 201);
        assertThat(task.get("userId").asText()).isEqualTo(account.id());
        return task.get("id").asText();
    }

    private JsonNode data(ResultActions actions, int expected) throws Exception {
        return json.readTree(actions.andExpect(status().is(expected)).andReturn()
            .getResponse().getContentAsByteArray()).get("data");
    }

    private ResultActions call(org.springframework.http.HttpMethod method, String path, String token, Object body)
            throws Exception {
        var request = request(method, "/api/v1" + path);
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.contentType("application/json").content(json.writeValueAsBytes(body));
        return mvc.perform(request);
    }
}
