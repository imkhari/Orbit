package com.orbit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbit.entity.FocusSession;
import com.orbit.entity.StreakHistory;
import com.orbit.entity.Subtask;
import com.orbit.entity.Task;
import com.orbit.exception.GlobalExceptionHandler;
import com.orbit.repository.BoardRepository;
import com.orbit.repository.FocusSessionRepository;
import com.orbit.repository.StreakHistoryRepository;
import com.orbit.repository.SubtaskRepository;
import com.orbit.repository.TaskRepository;
import com.orbit.service.GoogleClient;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("sqlite")
@AutoConfigureMockMvc
class OrbitCoreBehaviorsIntegrationTest {
    private static final Path DATABASE = testDatabase();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private SubtaskRepository subtaskRepository;

    @Autowired
    private FocusSessionRepository focusSessionRepository;

    @Autowired
    private StreakHistoryRepository streakHistoryRepository;

    @Autowired
    private GlobalExceptionHandler exceptionHandler;

    @MockBean
    private GoogleClient google;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + DATABASE + "?foreign_keys=on&busy_timeout=5000");
        registry.add("orbit.demo.seed", () -> false);
        registry.add("orbit.demo.anonymous", () -> false);
        registry.add("orbit.ai.gemini.api-key", () -> "demo_key");
        registry.add("orbit.jwt.secret", () -> "");
        registry.add("orbit.jwt.access-token-expiration-ms", () -> 300_000);
    }

    private static Path testDatabase() {
        try {
            Path database = Files.createTempFile("orbit-behaviors-", ".sqlite");
            database.toFile().deleteOnExit();
            return database;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot create test database", error);
        }
    }

    @Test
    void apiRootHasNoPageAndReturns404WithoutInternalDetails() throws Exception {
        mvc.perform(request(GET, "/"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("Đường dẫn này chưa có trong Orbit API."))
            .andExpect(jsonPath("$.data").doesNotExist());
        mvc.perform(request(GET, "/api/v1/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void deleteBoardAndTaskCleanlyPreserveFocusHistoryAndBlockCrossAccountDeletion() throws Exception {
        Account owner = register("del-owner");
        Account other = register("del-other");

        JsonNode boards = data(call(GET, "/boards", owner.access(), null), 200);
        UUID emptyBoardId = UUID.fromString(boards.get(0).get("id").asText());
        UUID archivedBoardId = UUID.fromString(boards.get(1).get("id").asText());
        UUID deletedBoardId = UUID.fromString(boards.get(2).get("id").asText());

        // 1. Xóa bảng trống
        call(DELETE, "/boards/" + emptyBoardId, owner.access(), null).andExpect(status().isOk());
        assertThat(boardRepository.findById(emptyBoardId)).isEmpty();

        // 2. Lưu trữ bảng có việc -> chỉ ẩn bảng, giữ nguyên task/subtask/focus
        UUID archivedTaskId = createTask(owner, archivedBoardId, "archived-ck-" + UUID.randomUUID(), "Việc lưu trữ");
        addSubtask(owner, archivedTaskId, "Bước lưu trữ");
        logFocusSession(owner, archivedTaskId, 25, true, "arch-fs-" + UUID.randomUUID());
        call(PATCH, "/boards/" + archivedBoardId + "/archive", owner.access(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isArchived").value(true));
        assertThat(boardRepository.findById(archivedBoardId)).isPresent();
        assertThat(taskRepository.findById(archivedTaskId)).isPresent();
        assertThat(subtaskRepository.findByTaskIdOrderByStepOrderAsc(archivedTaskId)).hasSize(1);

        // 3. Xóa một việc có checklist, phiên tập trung và Idempotency-Key
        String taskCaptureKey = "task-del-" + UUID.randomUUID();
        UUID standaloneTaskId = createTask(owner, archivedBoardId, taskCaptureKey, "Việc cần xóa riêng");
        addSubtask(owner, standaloneTaskId, "Bước 1");
        addSubtask(owner, standaloneTaskId, "Bước 2");
        UUID standaloneSessionId = logFocusSession(owner, standaloneTaskId, 25, true, "task-fs-" + UUID.randomUUID());
        int xpBeforeDelete = streakHistoryRepository.findByUserId(owner.id()).orElseThrow().getTotalXp();

        call(DELETE, "/tasks/" + standaloneTaskId, owner.access(), null).andExpect(status().isOk());
        assertThat(taskRepository.findById(standaloneTaskId)).isEmpty();
        assertThat(subtaskRepository.findByTaskIdOrderByStepOrderAsc(standaloneTaskId)).isEmpty();
        FocusSession preservedAfterTaskDelete = focusSessionRepository.findById(standaloneSessionId).orElseThrow();
        assertThat(preservedAfterTaskDelete.getTask()).isNull();
        assertThat(streakHistoryRepository.findByUserId(owner.id()).orElseThrow().getTotalXp()).isEqualTo(xpBeforeDelete);

        // Ngăn đồng bộ ngoại tuyến cũ tái tạo việc vừa xóa
        mvc.perform(request(POST, "/api/v1/tasks")
                .header("Authorization", "Bearer " + owner.access())
                .header("Idempotency-Key", taskCaptureKey)
                .contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("title", "Việc cũ gửi lại"))))
                .andExpect(status().isGone());

        // 4. Xóa bảng có việc, checklist, phiên tập trung và bản ghi ngoại tuyến
        String boardTaskCaptureKey = "board-del-" + UUID.randomUUID();
        UUID boardTaskId = createTask(owner, deletedBoardId, boardTaskCaptureKey, "Việc trong bảng bị xóa");
        addSubtask(owner, boardTaskId, "Bước trong bảng");
        UUID boardSessionId = logFocusSession(owner, boardTaskId, 25, true, "board-fs-" + UUID.randomUUID());
        int xpBeforeBoardDelete = streakHistoryRepository.findByUserId(owner.id()).orElseThrow().getTotalXp();

        // Tài khoản khác không thể xóa bảng hay việc của owner
        call(DELETE, "/boards/" + deletedBoardId, other.access(), null).andExpect(status().isNotFound());
        call(DELETE, "/tasks/" + boardTaskId, other.access(), null).andExpect(status().isNotFound());
        assertThat(boardRepository.findById(deletedBoardId)).isPresent();
        assertThat(taskRepository.findById(boardTaskId)).isPresent();

        call(DELETE, "/boards/" + deletedBoardId, owner.access(), null).andExpect(status().isOk());
        assertThat(boardRepository.findById(deletedBoardId)).isEmpty();
        assertThat(taskRepository.findById(boardTaskId)).isEmpty();
        assertThat(subtaskRepository.findByTaskIdOrderByStepOrderAsc(boardTaskId)).isEmpty();
        FocusSession preservedAfterBoardDelete = focusSessionRepository.findById(boardSessionId).orElseThrow();
        assertThat(preservedAfterBoardDelete.getTask()).isNull();
        assertThat(streakHistoryRepository.findByUserId(owner.id()).orElseThrow().getTotalXp()).isEqualTo(xpBeforeBoardDelete);

        // Lịch sử phiên tập trung hôm nay vẫn đọc bình thường (không lỗi 500 vì dangling FK)
        call(GET, "/focus/sessions/today", owner.access(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3));

        // Ngăn đồng bộ ngoại tuyến cũ tái tạo việc thuộc bảng đã xóa
        mvc.perform(request(POST, "/api/v1/tasks")
                .header("Authorization", "Bearer " + owner.access())
                .header("Idempotency-Key", boardTaskCaptureKey)
                .contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("title", "Việc thuộc bảng đã xóa"))))
                .andExpect(status().isGone());
    }

    @Test
    void midTransactionFailureRollsBackBoardDeletionCompletelyWithoutSqlLeak() throws Exception {
        Account owner = register("rollback-owner");
        UUID boardId = UUID.fromString(data(call(GET, "/boards", owner.access(), null), 200).get(0).get("id").asText());
        String captureKey = "rollback-ck-" + UUID.randomUUID();
        UUID taskId = createTask(owner, boardId, captureKey, "Việc cần bảo toàn khi rollback");
        addSubtask(owner, taskId, "Bước kiểm tra rollback");
        UUID sessionId = logFocusSession(owner, taskId, 25, true, "rollback-fs-" + UUID.randomUUID());

        jdbc.execute("""
            CREATE TRIGGER abort_board_delete_test
            BEFORE DELETE ON boards
            BEGIN
                SELECT RAISE(ABORT, 'simulated failure');
            END;
            """);
        try {
            String body = call(DELETE, "/boards/" + boardId, owner.access(), null)
                    .andExpect(status().isInternalServerError())
                    .andReturn().getResponse().getContentAsString();
            assertThat(body).doesNotContain("SQL").doesNotContain("simulated failure").doesNotContain("WIP");
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS abort_board_delete_test");
        }

        // Tất cả dữ liệu liên quan phải nguyên vẹn do rollback cùng 1 transaction
        assertThat(boardRepository.findById(boardId)).isPresent();
        assertThat(taskRepository.findById(taskId)).isPresent();
        assertThat(subtaskRepository.findByTaskIdOrderByStepOrderAsc(taskId)).hasSize(1);
        FocusSession session = focusSessionRepository.findById(sessionId).orElseThrow();
        assertThat(session.getTask()).isNotNull();
        assertThat(session.getTask().getId()).isEqualTo(taskId);
        String capturedTaskId = jdbc.queryForObject(
                "SELECT task_id FROM task_captures WHERE owner_id = ? AND capture_key = ?",
                String.class, owner.id().toString(), captureKey);
        assertThat(capturedTaskId).isEqualTo(taskId.toString());
    }

    @Test
    void calendarSyncDeletesOrphanedEventsForDeletedTasksAndBoardsWithoutAffectingOtherEvents() throws Exception {
        when(google.ready(true)).thenReturn(true);
        when(google.authorizationUrl(anyString(), anyString(), eq(true)))
                .thenAnswer(call -> "https://accounts.google.com/auth?state=" + call.getArgument(0));
        when(google.exchange(eq("test-code"), anyString())).thenReturn(json.valueToTree(Map.of(
                "access_token", "external", "refresh_token", "renew", "scope", GoogleClient.CALENDAR_SCOPE)));
        when(google.profile("external")).thenReturn(json.valueToTree(Map.of(
                "sub", "cal-sub-" + UUID.randomUUID(), "email", "cal-del-" + UUID.randomUUID() + "@example.com",
                "email_verified", true, "name", "Cal User")));
        when(google.createCalendar("external")).thenReturn("orbit-calendar");
        when(google.encrypt("renew")).thenReturn("encrypted");
        when(google.decrypt("encrypted")).thenReturn("renew");
        when(google.refresh("renew")).thenReturn(json.valueToTree(Map.of("access_token", "refreshed")));

        Account owner = register("cal-del");
        JsonNode flow = data(call(POST, "/google/calendar/start", owner.access(), null), 200);
        String state = flow.path("authorizationUrl").asText().split("state=")[1];
        mvc.perform(request(GET, "/api/v1/google/callback").param("state", state).param("code", "test-code"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
        call(POST, "/google/account/finish", owner.access(), Map.of("ticket", flow.path("ticket").asText()))
                .andExpect(status().isOk());

        JsonNode boards = data(call(GET, "/boards", owner.access(), null), 200);
        UUID boardKeep = UUID.fromString(boards.get(0).get("id").asText());
        UUID boardDelete = UUID.fromString(boards.get(1).get("id").asText());

        UUID deletedTaskId = createTask(owner, boardKeep, "cal-t1-" + UUID.randomUUID(), "Xóa trực tiếp");
        UUID boardDeletedTaskId = createTask(owner, boardDelete, "cal-t2-" + UUID.randomUUID(), "Xóa cùng bảng");
        UUID survivingTaskId = createTask(owner, boardKeep, "cal-t3-" + UUID.randomUUID(), "Giữ lại");

        String deadline = "2026-12-05T09:00:00Z";
        for (UUID id : List.of(deletedTaskId, boardDeletedTaskId, survivingTaskId)) {
            call(PUT, "/tasks/" + id, owner.access(), Map.of("deadline", deadline, "estimatedMinutes", 20))
                    .andExpect(status().isOk());
        }

        call(DELETE, "/tasks/" + deletedTaskId, owner.access(), null).andExpect(status().isOk());
        call(DELETE, "/boards/" + boardDelete, owner.access(), null).andExpect(status().isOk());

        String evDeleted = "orbit" + deletedTaskId.toString().replace("-", "");
        String evBoardDeleted = "orbit" + boardDeletedTaskId.toString().replace("-", "");
        String evSurviving = "orbit" + survivingTaskId.toString().replace("-", "");

        var eventsPayload = Map.of("items", List.of(
                orbitEvent(evDeleted, "\"e1\"", owner.id(), deletedTaskId, "Xóa trực tiếp", deadline),
                orbitEvent(evBoardDeleted, "\"e2\"", owner.id(), boardDeletedTaskId, "Xóa cùng bảng", deadline),
                orbitEvent(evSurviving, "\"e3\"", owner.id(), survivingTaskId, "Giữ lại", deadline),
                Map.of("id", "personal-event-1", "etag", "\"other\"", "summary", "Sự kiện khác")
        ));
        when(google.events("refreshed", "orbit-calendar", null)).thenReturn(json.valueToTree(eventsPayload));

        call(POST, "/google/calendar/sync", owner.access(), null).andExpect(status().isOk());

        verify(google).deleteEvent("refreshed", "orbit-calendar", evDeleted, "\"e1\"");
        verify(google).deleteEvent("refreshed", "orbit-calendar", evBoardDeleted, "\"e2\"");
        verify(google, never()).deleteEvent(eq("refreshed"), eq("orbit-calendar"), eq(evSurviving), anyString());
        verify(google, never()).deleteEvent(eq("refreshed"), eq("orbit-calendar"), eq("personal-event-1"), anyString());
        verify(google, never()).writeEvent(eq("refreshed"), eq("orbit-calendar"), eq(evDeleted), anyString(), argThat(m -> true));
        verify(google, never()).writeEvent(eq("refreshed"), eq("orbit-calendar"), eq(evBoardDeleted), anyString(), argThat(m -> true));
    }

    @Test
    void errorClassificationDistinguishesWipBoardLimitAndGenericConflicts() throws Exception {
        Account owner = register("wip-race");
        UUID boardId = UUID.fromString(data(call(GET, "/boards", owner.access(), null), 200).get(0).get("id").asText());
        UUID task1 = createTask(owner, boardId, "wip-1-" + UUID.randomUUID(), "Việc 1");
        UUID task2 = createTask(owner, boardId, "wip-2-" + UUID.randomUUID(), "Việc 2");

        var executor = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(1);
            var f1 = executor.submit(() -> {
                ready.await();
                return call(PATCH, "/tasks/" + task1 + "/status", owner.access(), Map.of("status", "DOING"))
                        .andReturn().getResponse();
            });
            var f2 = executor.submit(() -> {
                ready.await();
                return call(PATCH, "/tasks/" + task2 + "/status", owner.access(), Map.of("status", "DOING"))
                        .andReturn().getResponse();
            });
            ready.countDown();
            var r1 = f1.get(15, TimeUnit.SECONDS);
            var r2 = f2.get(15, TimeUnit.SECONDS);

            List<Integer> statuses = List.of(r1.getStatus(), r2.getStatus());
            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            String conflictBody = r1.getStatus() == 409
                    ? r1.getContentAsString(StandardCharsets.UTF_8)
                    : r2.getContentAsString(StandardCharsets.UTF_8);
            JsonNode conflictJson = json.readTree(conflictBody);
            assertThat(conflictJson.path("data").path("rule").asText()).isEqualTo("SINGLE_TASK_WIP_LIMIT");
            assertThat(conflictJson.path("message").asText()).contains("Đơn nhiệm");
        } finally {
            executor.shutdownNow();
        }

        // Tạo bảng thứ 6 và bỏ lưu trữ vượt mốc 5 bảng phải trả 409 đúng thông điệp giới hạn bảng
        call(POST, "/boards", owner.access(), Map.of("title", "Bảng 4")).andExpect(status().isCreated());
        UUID archivedId = UUID.fromString(data(call(POST, "/boards", owner.access(), Map.of("title", "Bảng 5")), 201)
                .path("id").asText());
        call(POST, "/boards", owner.access(), Map.of("title", "Bảng 6")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("5 bảng hoạt động")));

        call(PATCH, "/boards/" + archivedId + "/archive", owner.access(), null).andExpect(status().isOk());
        call(POST, "/boards", owner.access(), Map.of("title", "Bảng 6 thay thế")).andExpect(status().isCreated());
        call(PUT, "/boards/" + archivedId, owner.access(), Map.of("isArchived", false)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("5 bảng hoạt động")));

        // Lỗi DataIntegrityViolationException không phải WIP không được gán nhầm thông điệp WIP hay lộ SQL
        var nonWip = new DataIntegrityViolationException(
                "could not execute statement",
                new ConstraintViolationException("FK failed", new SQLException("FOREIGN KEY constraint failed"), "fk_other"));
        var nonWipResponse = exceptionHandler.handleDataIntegrityViolation(nonWip);
        assertThat(nonWipResponse.getStatusCode().value()).isEqualTo(409);
        String serialized = json.writeValueAsString(nonWipResponse.getBody());
        assertThat(serialized).doesNotContain("SINGLE_TASK_WIP_LIMIT").doesNotContain("Đơn nhiệm").doesNotContain("FOREIGN KEY");

        var wipViaSql = new DataIntegrityViolationException(
                "unique index",
                new ConstraintViolationException("WIP", new SQLException("UNIQUE constraint failed: tasks.user_id"), "idx_user_single_active_doing"));
        var wipResponse = exceptionHandler.handleDataIntegrityViolation(wipViaSql);
        assertThat(wipResponse.getStatusCode().value()).isEqualTo(409);
        assertThat(json.writeValueAsString(wipResponse.getBody())).contains("SINGLE_TASK_WIP_LIMIT");
    }

    @Test
    void profileDisplayNamePersistsVietnameseDiacriticsAndRejectsBlankInput() throws Exception {
        Account account = register("profile-user");

        call(PUT, "/auth/me/profile", account.access(), Map.of("displayName", "  Trần Minh Khôi  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("Trần Minh Khôi"));

        call(GET, "/auth/me", account.access(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("Trần Minh Khôi"));

        call(POST, "/auth/login", null, Map.of("email", account.email(), "password", account.password()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.displayName").value("Trần Minh Khôi"));

        // Tên trống / toàn khoảng trắng / quá ngắn bị từ chối và giữ nguyên tên cũ
        call(PUT, "/auth/me/profile", account.access(), Map.of("displayName", "")).andExpect(status().isBadRequest());
        call(PUT, "/auth/me/profile", account.access(), Map.of("displayName", "   ")).andExpect(status().isBadRequest());
        call(PUT, "/auth/me/profile", account.access(), Map.of("displayName", "A")).andExpect(status().isBadRequest());

        call(GET, "/auth/me", account.access(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("Trần Minh Khôi"));
    }

    @Test
    void streakFreezeAndAntiDuplicateXpWorkEndToEndAcrossEndpointsAndLegacyRows() throws Exception {
        Account account = register("streak-xp");
        UUID boardId = UUID.fromString(data(call(GET, "/boards", account.access(), null), 200).get(0).get("id").asText());
        String tz = "Asia/Ho_Chi_Minh";
        LocalDate localToday = LocalDate.now(ZoneId.of(tz));

        // 1. Hoàn thành 1 việc -> +10 XP, streak = 1; kéo lại TODO rồi DONE lại -> không cộng trùng XP
        UUID task1 = createTask(account, boardId, "xp-t1-" + UUID.randomUUID(), "Nhiệm vụ 1");
        call(PATCH, "/tasks/" + task1 + "/status", account.access(), Map.of("status", "DONE")).andExpect(status().isOk());
        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalXp").value(10))
                .andExpect(jsonPath("$.data.currentStreak").value(1));

        call(PATCH, "/tasks/" + task1 + "/status", account.access(), Map.of("status", "TODO")).andExpect(status().isOk());
        call(PATCH, "/tasks/" + task1 + "/status", account.access(), Map.of("status", "DONE")).andExpect(status().isOk());
        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalXp").value(10));

        // 2. Subtask tick -> +5 XP; untick + tick lại -> không cộng trùng; subtask khác -> +5 XP
        JsonNode bulkRes = data(call(POST, "/tasks/" + task1 + "/subtasks/bulk", account.access(), Map.of("subtasks", List.of(
                Map.of("title", "Bước A", "estimatedMinutes", 4, "energyLevel", "LOW", "stepOrder", 1, "isCompleted", false),
                Map.of("title", "Bước B", "estimatedMinutes", 4, "energyLevel", "LOW", "stepOrder", 2, "isCompleted", false)
        ))), 201).path("subtasks");
        UUID s1 = UUID.fromString(bulkRes.get(0).path("id").asText());
        UUID s2 = UUID.fromString(bulkRes.get(1).path("id").asText());
        call(PATCH, "/tasks/" + task1 + "/subtasks/" + s1 + "/toggle", account.access(), null).andExpect(status().isOk());
        call(PATCH, "/tasks/" + task1 + "/subtasks/" + s1 + "/toggle", account.access(), null).andExpect(status().isOk());
        call(PATCH, "/tasks/" + task1 + "/subtasks/" + s1 + "/toggle", account.access(), null).andExpect(status().isOk());
        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalXp").value(15));
        call(PATCH, "/tasks/" + task1 + "/subtasks/" + s2 + "/toggle", account.access(), null).andExpect(status().isOk());
        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalXp").value(20));

        // 3. Focus session 25m với cùng Idempotency-Key không thưởng trùng; key khác vẫn thưởng +15 XP; 15m -> 0 XP
        String focusKey = "e2e-focus-" + UUID.randomUUID();
        mvc.perform(request(POST, "/api/v1/focus/sessions")
                .header("Authorization", "Bearer " + account.access())
                .header("Idempotency-Key", focusKey)
                .contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("taskId", task1, "durationMinutes", 25, "isCompleted", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.earnedXp").value(15));
        mvc.perform(request(POST, "/api/v1/focus/sessions")
                .header("Authorization", "Bearer " + account.access())
                .header("Idempotency-Key", focusKey)
                .contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("taskId", task1, "durationMinutes", 25, "isCompleted", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.earnedXp").value(0));

        // Phiên 15 phút vẫn lưu bình thường với 0 XP theo quy tắc hiện hành
        mvc.perform(request(POST, "/api/v1/focus/sessions")
                .header("Authorization", "Bearer " + account.access())
                .header("Idempotency-Key", "e2e-15m-" + UUID.randomUUID())
                .contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("taskId", task1, "durationMinutes", 15, "isCompleted", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.earnedXp").value(0));

        // Việc hợp lệ thứ 2 vẫn cộng +10 XP
        UUID task2 = createTask(account, boardId, "xp-t2-" + UUID.randomUUID(), "Nhiệm vụ 2");
        call(PATCH, "/tasks/" + task2 + "/status", account.access(), Map.of("status", "DONE")).andExpect(status().isOk());
        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalXp").value(45));

        // 4. Dữ liệu bản cũ (completionXpAwarded = null trên task/subtask đã DONE) không bị cộng lại XP
        Task legacyTask = taskRepository.findById(task2).orElseThrow();
        legacyTask.setCompletionXpAwarded(null);
        taskRepository.saveAndFlush(legacyTask);
        call(PATCH, "/tasks/" + task2 + "/status", account.access(), Map.of("status", "TODO")).andExpect(status().isOk());
        call(PATCH, "/tasks/" + task2 + "/status", account.access(), Map.of("status", "DONE")).andExpect(status().isOk());
        Subtask legacySubtask = subtaskRepository.findById(s1).orElseThrow();
        legacySubtask.setCompletionXpAwarded(null);
        subtaskRepository.saveAndFlush(legacySubtask);
        call(PATCH, "/tasks/" + task1 + "/subtasks/" + s1 + "/toggle", account.access(), null).andExpect(status().isOk());
        call(PATCH, "/tasks/" + task1 + "/subtasks/" + s1 + "/toggle", account.access(), null).andExpect(status().isOk());
        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalXp").value(45));

        // 5. Kiểm tra Streak Freeze bỏ lỡ 0, 1, 2 và > số khiên qua DB + endpoint GET /users/me/streak
        StreakHistory history = streakHistoryRepository.findByUserId(account.id()).orElseThrow();
        history.setCurrentStreak(5);
        history.setLongestStreak(5);
        history.setFreezeCredits(2);
        history.setLastActiveDate(localToday.minusDays(1)); // bỏ lỡ 0 ngày
        history.setLastProtectedDate(null);
        history.setStreakState(StreakHistory.StreakState.ACTIVE);
        streakHistoryRepository.saveAndFlush(history);

        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(5))
                .andExpect(jsonPath("$.data.freezeCredits").value(2))
                .andExpect(jsonPath("$.data.streakState").value("ACTIVE"));

        history = streakHistoryRepository.findByUserId(account.id()).orElseThrow();
        history.setLastActiveDate(localToday.minusDays(2)); // bỏ lỡ 1 ngày
        history.setLastProtectedDate(null);
        history.setFreezeCredits(2);
        history.setStreakState(StreakHistory.StreakState.ACTIVE);
        streakHistoryRepository.saveAndFlush(history);

        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(5))
                .andExpect(jsonPath("$.data.freezeCredits").value(1))
                .andExpect(jsonPath("$.data.streakState").value("FROZEN"));

        history = streakHistoryRepository.findByUserId(account.id()).orElseThrow();
        history.setLastActiveDate(localToday.minusDays(3)); // bỏ lỡ 2 ngày
        history.setLastProtectedDate(null);
        history.setFreezeCredits(2);
        history.setStreakState(StreakHistory.StreakState.ACTIVE);
        streakHistoryRepository.saveAndFlush(history);

        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(5))
                .andExpect(jsonPath("$.data.freezeCredits").value(0))
                .andExpect(jsonPath("$.data.streakState").value("FROZEN"));
        // Đọc lại cùng ngày không trừ thêm hay đổi trạng thái
        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(5))
                .andExpect(jsonPath("$.data.freezeCredits").value(0))
                .andExpect(jsonPath("$.data.streakState").value("FROZEN"));
        assertThat(streakHistoryRepository.findByUserId(account.id()).orElseThrow().getLastActiveDate())
                .isEqualTo(localToday.minusDays(3));

        // Bỏ lỡ vượt số khiên -> RESET nhưng giữ nguyên XP (45) và longestStreak (5), sau đó làm việc mới bắt đầu lại chuỗi = 1
        history = streakHistoryRepository.findByUserId(account.id()).orElseThrow();
        history.setLastActiveDate(localToday.minusDays(4));
        history.setLastProtectedDate(null);
        history.setFreezeCredits(1);
        history.setStreakState(StreakHistory.StreakState.ACTIVE);
        streakHistoryRepository.saveAndFlush(history);

        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(0))
                .andExpect(jsonPath("$.data.longestStreak").value(5))
                .andExpect(jsonPath("$.data.totalXp").value(45))
                .andExpect(jsonPath("$.data.streakState").value("RESET"));

        UUID task3 = createTask(account, boardId, "xp-t3-" + UUID.randomUUID(), "Nhiệm vụ khôi phục chuỗi");
        call(PATCH, "/tasks/" + task3 + "/status", account.access(), Map.of("status", "DONE")).andExpect(status().isOk());
        call(GET, "/users/me/streak", account.access(), null, tz)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(1))
                .andExpect(jsonPath("$.data.longestStreak").value(5))
                .andExpect(jsonPath("$.data.totalXp").value(55))
                .andExpect(jsonPath("$.data.streakState").value("ACTIVE"));
    }

    private Map<String, Object> orbitEvent(String eventId, String etag, UUID ownerId, UUID taskId, String summary, String deadline) {
        return Map.of(
                "id", eventId,
                "etag", etag,
                "updated", "2026-12-01T08:00:00Z",
                "summary", summary,
                "start", Map.of("dateTime", "2026-12-05T08:40:00Z"),
                "end", Map.of("dateTime", deadline),
                "extendedProperties", Map.of("private", Map.of(
                        "orbitOwner", ownerId.toString(),
                        "orbitTask", taskId.toString(),
                        "orbitDeadline", deadline
                ))
        );
    }

    private record Account(UUID id, String email, String password, String access) {}

    private Account register(String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        String password = "Orbit-test-only-2026!";
        JsonNode created = data(call(POST, "/auth/register", null, Map.of(
                "email", email, "password", password, "displayName", prefix)), 201);
        JsonNode session = data(call(POST, "/auth/login", null, Map.of(
                "email", email, "password", password)), 200);
        return new Account(UUID.fromString(created.get("id").asText()), email, password, session.get("accessToken").asText());
    }

    private UUID createTask(Account account, UUID boardId, String captureKey, String title) throws Exception {
        String body = mvc.perform(request(POST, "/api/v1/tasks")
                .header("Authorization", "Bearer " + account.access())
                .header("Idempotency-Key", captureKey)
                .contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("title", title, "boardId", boardId))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(body).path("data").path("id").asText());
    }

    private UUID addSubtask(Account account, UUID taskId, String title) throws Exception {
        List<Subtask> existing = subtaskRepository.findByTaskIdOrderByStepOrderAsc(taskId);
        List<Map<String, Object>> payload = new java.util.ArrayList<>();
        for (Subtask step : existing) {
            payload.add(Map.of(
                    "title", step.getTitle(),
                    "estimatedMinutes", step.getEstimatedMinutes(),
                    "energyLevel", step.getEnergyLevel().name(),
                    "stepOrder", step.getStepOrder(),
                    "isCompleted", Boolean.TRUE.equals(step.getIsCompleted())
            ));
        }
        payload.add(Map.of(
                "title", title,
                "estimatedMinutes", 4,
                "energyLevel", "LOW",
                "stepOrder", existing.size() + 1,
                "isCompleted", false
        ));
        JsonNode taskNode = data(call(POST, "/tasks/" + taskId + "/subtasks/bulk", account.access(), Map.of("subtasks", payload)), 201);
        JsonNode subtasksNode = taskNode.path("subtasks");
        return UUID.fromString(subtasksNode.get(subtasksNode.size() - 1).path("id").asText());
    }

    private UUID logFocusSession(Account account, UUID taskId, int duration, boolean completed, String key) throws Exception {
        String body = mvc.perform(request(POST, "/api/v1/focus/sessions")
                .header("Authorization", "Bearer " + account.access())
                .header("Idempotency-Key", key)
                .contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("taskId", taskId, "durationMinutes", duration, "isCompleted", completed))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(body).path("data").path("id").asText());
    }

    private JsonNode data(ResultActions actions, int expected) throws Exception {
        return json.readTree(actions.andExpect(status().is(expected)).andReturn()
                .getResponse().getContentAsByteArray()).get("data");
    }

    private ResultActions call(HttpMethod method, String path, String token, Object body) throws Exception {
        return call(method, path, token, body, null);
    }

    private ResultActions call(HttpMethod method, String path, String token, Object body, String tz) throws Exception {
        var req = request(method, "/api/v1" + path);
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (tz != null) req.header("X-Timezone-Offset", tz);
        if (body != null) req.contentType("application/json").content(json.writeValueAsBytes(body));
        return mvc.perform(req);
    }
}
