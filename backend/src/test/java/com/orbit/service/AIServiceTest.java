package com.orbit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbit.dto.response.AIDecomposeResponse;
import com.orbit.entity.Task;
import com.orbit.service.impl.AIServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
class AIServiceTest {
    private final ObjectMapper json = new ObjectMapper();
    @Mock private TaskOwnership ownership;
    private AIServiceImpl service;
    private MockRestServiceServer gemini;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com");
        gemini = MockRestServiceServer.bindTo(builder).build();
        service = new AIServiceImpl(ownership, json, builder.build());
        ReflectionTestUtils.setField(service, "modelName", "gemini-3.5-flash-lite");
    }

    @AfterEach
    void close() {
        service.stop();
    }

    @Test
    void picksBilingualFallbackBasedOnTaskTitleWhenKeyIsAbsent() {
        Task writing = task("Viết báo cáo AI", "Chương 2");
        Task study = task("Học TOPIK", "Ôn từ vựng bài 3");
        AIDecomposeResponse vietnamese = service.decomposeTask(writing.getId(), false);
        AIDecomposeResponse english = service.decomposeTask(study.getId(), true);
        assertThat(vietnamese.isFallback()).isTrue();
        assertThat(english.isFallback()).isTrue();
        assertThat(vietnamese.suggestedSubtasks().get(0).title()).contains("soạn thảo");
        assertThat(english.suggestedSubtasks().get(0).title()).contains("study material");
        assertThat(english.suggestedSubtasks()).hasSize(3);
        Task draft = task("Draft a polite email", "Do not send it");
        assertThat(service.decomposeTask(draft.getId(), true).suggestedSubtasks().get(0).title()).contains("draft");
    }

    @Test
    void usesStructuredProviderOutputAndSendsOnlyRelevantTaskContent() throws Exception {
        useMockKey();
        Task task = task("Học TOPIK", "Ôn từ vựng bài 3");
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(header("x-goog-api-key", "mock-key"))
                .andExpect(jsonPath("$.generationConfig.responseJsonSchema.properties.steps.minItems").value(3))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value(containsString("in English")))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value(containsString("sum of the proposed minutes must fit it")))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value(containsString("environments actually mentioned")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("Ôn từ vựng bài 3")))
                .andRespond(withSuccess(response("Open lesson 3 and mark five words", 3), MediaType.APPLICATION_JSON));
        AIDecomposeResponse result = service.decomposeTask(task.getId(), true);
        assertThat(result.isFallback()).isFalse();
        assertThat(result.suggestedSubtasks()).hasSize(3);
        assertThat(result.suggestedSubtasks().get(0).title()).contains("lesson 3");
        assertThat(result.suggestedSubtasks().get(0).isRecommendedStarter()).isTrue();
        assertThat(result.estimatedTotalMinutes()).isEqualTo(16);
        gemini.verify();
    }

    @Test
    void keepsTheVietnameseStarterForADifferentKindOfTask() throws Exception {
        useMockKey();
        Task task = task("Dọn phòng", "Bắt đầu ở ngăn bàn");
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value(containsString("in Vietnamese")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("ngăn bàn")))
                .andRespond(withSuccess(response("Mở ngăn bàn và lấy giấy vụn ra", 2), MediaType.APPLICATION_JSON));
        AIDecomposeResponse result = service.decomposeTask(task.getId(), false);
        assertThat(result.isFallback()).isFalse();
        assertThat(result.suggestedSubtasks().get(0).title()).contains("ngăn bàn");
        gemini.verify();
    }

    @Test
    void fallsBackWhenProviderInventsAnOverlongStarter() throws Exception {
        useMockKey();
        Task task = task("Dọn phòng", "Bắt đầu ở bàn");
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andRespond(withSuccess(response("Dọn cả phòng", 15), MediaType.APPLICATION_JSON));
        AIDecomposeResponse result = service.decomposeTask(task.getId(), false);
        assertThat(result.isFallback()).isTrue();
        assertThat(result.suggestedSubtasks().get(0).estimatedMinutes()).isBetween(1, 4);
        assertThat(result.suggestedSubtasks().get(0).title()).contains("góc nhỏ");
        gemini.verify();
    }

    @Test
    void returnsFallbackWhileProviderIsStillResponding() throws Exception {
        useMockKey();
        Task task = task("Write an email", "Send a meeting recap");
        ReflectionTestUtils.setField(service, "timeoutMs", 150L);
        var waiting = withSuccess(response("Open an email draft", 2), MediaType.APPLICATION_JSON);
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andRespond(request -> {
                    try { Thread.sleep(2000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                    return waiting.createResponse(request);
                });
        AIDecomposeResponse result = service.decomposeTask(task.getId(), true);
        assertThat(result.isFallback()).isTrue();
        assertThat(result.suggestedSubtasks()).hasSize(3);
    }

    @Test
    void providerReceivesSanitizedCopyAndOriginalTaskRemainsUnchanged() throws Exception {
        useMockKey();
        Task task = task("Gửi báo cáo tới student@example.com", "Địa chỉ: 123 đường Nguyễn Trãi, Quận 1\nGọi 0901234567");
        var owner = com.orbit.entity.User.builder().displayName("Nguyễn Văn An").email("owner@example.com").build();
        when(ownership.account()).thenReturn(owner);
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andExpect(request -> {
                String body = ((org.springframework.mock.http.client.MockClientHttpRequest) request).getBodyAsString();
                assertThat(body).contains("[EMAIL]", "[ADDRESS]").doesNotContain("student@example.com", "Nguyễn Trãi", "0901234567", "owner@example.com");
            }).andRespond(withSuccess(response("Open the report", 3), MediaType.APPLICATION_JSON));
        assertThat(service.decomposeTask(task.getId(), true).isFallback()).isFalse();
        assertThat(task.getTitle()).contains("student@example.com");
        assertThat(task.getDescription()).contains("0901234567", "Nguyễn Trãi");
        gemini.verify();
    }

    @Test
    @org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
    void quotaFailureFallsBackWithoutLoggingProviderBody(org.springframework.boot.test.system.CapturedOutput output) {
        useMockKey();
        Task task = task("Draft an email", "Private note");
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators
                .withStatus(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS)
                .body("private-provider-body mock-key"));
        assertThat(service.decomposeTask(task.getId(), true).isFallback()).isTrue();
        assertThat(output.getOut()).contains("HTTP 429").doesNotContain("private-provider-body", "mock-key", "Private note");
        gemini.verify();
    }

    @Test
    void fallbackUsesExplicitVietnameseAndEnglishBudgetsWithoutReadingDatesAsBudgets() {
        for (String notes : List.of("Tôi chỉ có 10 phút.", "I have 10 minutes available.")) {
            Task task = task("Học tiếng Anh", notes);
            var result = service.decomposeTask(task.getId(), false);
            assertThat(result.isFallback()).isTrue();
            assertThat(result.estimatedTotalMinutes()).isEqualTo(10);
            assertThat(result.suggestedSubtasks()).hasSize(3).allSatisfy(step -> assertThat(step.estimatedMinutes()).isBetween(1, 20));
            assertThat(result.suggestedSubtasks().get(0).estimatedMinutes()).isBetween(1, 4);
        }
        Task dated = task("Học tiếng Anh", "Hạn nộp ngày 10/12/2026");
        assertThat(service.decomposeTask(dated.getId(), false).estimatedTotalMinutes()).isEqualTo(29);
    }

    @Test
    void fallbackFollowsTaskIntentRatherThanVietnameseSubstrings() {
        Task cleaning = task("Dọn mặt bàn học trước khi ôn bài", "Start small");
        assertThat(service.decomposeTask(cleaning.getId(), false).suggestedSubtasks().get(0).title()).contains("dọn");
        Task coding = task("Sửa lỗi nút lưu không phản hồi trong React", "Existing repo");
        assertThat(service.decomposeTask(coding.getId(), false).suggestedSubtasks().get(0).title()).contains("IDE");
        Task paperwork = task("Chuẩn bị giấy tờ đăng ký học phần", "Existing requirements");
        assertThat(service.decomposeTask(paperwork.getId(), false).suggestedSubtasks().get(0).title()).contains("giấy tờ");
        Task other = task("Không biết bắt đầu", "A vague task");
        assertThat(service.decomposeTask(other.getId(), false).suggestedSubtasks().get(0).title()).contains("Chuẩn bị");
    }

    @Test
    void compactProviderPayloadMapsBackToTheUnchangedPublicResponse() throws Exception {
        useMockKey();
        Task task = task("Học TOPIK", "Use lesson 3");
        String compact = json.writeValueAsString(Map.of("steps", List.of(
            Map.of("a", "Open lesson 3", "m", 2, "e", "LOW"),
            Map.of("a", "Read five words", "m", 5, "e", "MEDIUM"),
            Map.of("a", "Write one sentence", "m", 3, "e", "LOW"))));
        String envelope = json.writeValueAsString(Map.of("candidates", List.of(Map.of("finishReason", "STOP",
            "content", Map.of("parts", List.of(Map.of("text", compact)))))));
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andExpect(jsonPath("$.generationConfig.responseJsonSchema.properties.steps.maxItems").value(3))
            .andExpect(jsonPath("$.generationConfig.maxOutputTokens").value(1024))
            .andRespond(withSuccess(envelope, MediaType.APPLICATION_JSON));
        var result = service.decomposeTask(task.getId(), true);
        assertThat(result.isFallback()).isFalse();
        assertThat(result.estimatedTotalMinutes()).isEqualTo(10);
        assertThat(result.suggestedSubtasks().get(0).title()).isEqualTo("Open lesson 3");
        assertThat(result.suggestedSubtasks().get(0).stepOrder()).isEqualTo(1);
        assertThat(result.suggestedSubtasks().get(0).energyLevel()).isEqualTo(Task.EnergyRequirement.LOW);
        gemini.verify();
    }

    @Test
    void compactOutputStillRejectsInvalidStarterAndPartialJson() throws Exception {
        useMockKey();
        Task task = task("Học TOPIK", "Existing material");
        for (String content : List.of(
                "{\"steps\":[{\"a\":\"Do everything\",\"m\":20,\"e\":\"LOW\"},{\"a\":\"Read\",\"m\":2,\"e\":\"LOW\"},{\"a\":\"Write\",\"m\":3,\"e\":\"LOW\"}]}",
                "{\"steps\":[{\"a\":\"Open")) {
            gemini.reset();
            gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andRespond(withSuccess(json.writeValueAsString(Map.of("candidates", List.of(Map.of("finishReason", "STOP",
                    "content", Map.of("parts", List.of(Map.of("text", content))))))), MediaType.APPLICATION_JSON));
            assertThat(service.decomposeTask(task.getId(), false).isFallback()).isTrue();
            gemini.verify();
        }
    }

    @Test
    void cancelledTransportCallsReleaseCapacityForTheNextRequest() throws Exception {
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        var workers = java.util.concurrent.Executors.newCachedThreadPool();
        var release = new java.util.concurrent.CountDownLatch(1);
        var count = new java.util.concurrent.atomic.AtomicInteger();
        String valid = response("Open the selected lesson", 2);
        server.setExecutor(workers);
        server.createContext("/v1beta/models/gemini-3.5-flash-lite:generateContent", exchange -> {
            try {
                exchange.getRequestBody().readAllBytes();
                if (count.incrementAndGet() <= 4) release.await(5, java.util.concurrent.TimeUnit.SECONDS);
                byte[] bytes = valid.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            catch (java.io.IOException cancelled) { /* Client cancelled the timed-out stream. */ }
            finally { exchange.close(); }
        });
        server.start();
        service.stop();
        org.springframework.http.client.ClientHttpRequestFactory factory = ReflectionTestUtils.invokeMethod(AIServiceImpl.class, "requestFactory");
        service = new AIServiceImpl(ownership, json, RestClient.builder()
            .baseUrl("http://127.0.0.1:" + server.getAddress().getPort()).requestFactory(factory).build());
        ReflectionTestUtils.setField(service, "modelName", "gemini-3.5-flash-lite");
        useMockKey();
        Task task = task("Học TOPIK", "Existing material");
        try {
            ReflectionTestUtils.setField(service, "timeoutMs", 250L);
            for (int i = 0; count.get() < 4 && i < 8; i++) assertThat(service.decomposeTask(task.getId(), true).isFallback()).isTrue();
            assertThat(count.get()).isEqualTo(4);
            ReflectionTestUtils.setField(service, "timeoutMs", 1000L);
            assertThat(service.decomposeTask(task.getId(), true).isFallback()).isFalse();
            assertThat(count.get()).isEqualTo(5);
        } finally { release.countDown(); server.stop(0); workers.shutdownNow(); }
    }

    @Test
    void retriesOneEarly503AndReturnsTheRealProviderResult() throws Exception {
        useMockKey();
        Task task = task("Học TOPIK", "Existing lesson");
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators
                .withStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(withSuccess(response("Open the selected lesson", 2), MediaType.APPLICATION_JSON));
        assertThat(service.decomposeTask(task.getId(), true).isFallback()).isFalse();
        gemini.verify();
    }

    @Test
    void respectsRetryAfterInsteadOfSendingAnotherRequest() {
        useMockKey();
        Task task = task("Học TOPIK", "Existing lesson");
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators
                .withStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE).header("Retry-After", "5"));
        assertThat(service.decomposeTask(task.getId(), true).isFallback()).isTrue();
        gemini.verify();
    }

    @Test
    void retries503AtMostOnce() {
        useMockKey();
        Task task = task("Học TOPIK", "Existing lesson");
        gemini.expect(org.springframework.test.web.client.ExpectedCount.twice(),
                requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators
                .withStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(service.decomposeTask(task.getId(), true).isFallback()).isTrue();
        gemini.verify();
    }

    @Test
    void retryAndSlowResponseShareTheOriginalDeadline() throws Exception {
        useMockKey();
        Task task = task("Học TOPIK", "Existing lesson");
        ReflectionTestUtils.setField(service, "timeoutMs", 1500L);
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators
                .withStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));
        var waiting = withSuccess(response("Open the selected lesson", 2), MediaType.APPLICATION_JSON);
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(request -> {
                try { Thread.sleep(2200); } catch (InterruptedException cancelled) { Thread.currentThread().interrupt(); }
                return waiting.createResponse(request);
            });
        long start = System.nanoTime();
        assertThat(service.decomposeTask(task.getId(), true).isFallback()).isTrue();
        long elapsed = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertThat(elapsed).isBetween(1200L, 1900L);
        gemini.verify();
    }

    @Test
    void acceptsAValidProviderResponseAfterThreeSecondsWithinTheNewBudget() throws Exception {
        useMockKey();
        Task task = task("Học TOPIK", "Existing lesson");
        var valid = withSuccess(response("Open the selected lesson", 2), MediaType.APPLICATION_JSON);
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(request -> {
                try { Thread.sleep(3200); } catch (InterruptedException cancelled) { Thread.currentThread().interrupt(); }
                return valid.createResponse(request);
            });
        long start = System.nanoTime();
        assertThat(service.decomposeTask(task.getId(), true).isFallback()).isFalse();
        assertThat(java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)).isBetween(3000L, 4800L);
        gemini.verify();
    }

    @Test
    void configuredWaitCannotExceedTheFiveSecondCap() throws Exception {
        useMockKey();
        Task task = task("Học TOPIK", "Existing lesson");
        ReflectionTestUtils.setField(service, "timeoutMs", 9000L);
        var valid = withSuccess(response("Open the selected lesson", 2), MediaType.APPLICATION_JSON);
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(request -> {
                try { Thread.sleep(6500); } catch (InterruptedException cancelled) { Thread.currentThread().interrupt(); }
                return valid.createResponse(request);
            });
        long start = System.nanoTime();
        assertThat(service.decomposeTask(task.getId(), true).isFallback()).isTrue();
        assertThat(java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)).isBetween(4800L, 5800L);
        gemini.verify();
    }

    private void useMockKey() {
        ReflectionTestUtils.setField(service, "apiKey", "mock-key");
    }

    private Task task(String title, String notes) {
        Task task = Task.builder().id(UUID.randomUUID()).title(title).description(notes)
                .energyRequired(Task.EnergyRequirement.LOW).build();
        when(ownership.require(task.getId())).thenReturn(task);
        return task;
    }

    private String response(String starter, int firstMinutes) throws Exception {
        String content = json.writeValueAsString(Map.of("subtasks", List.of(
                Map.of("title", starter, "estimatedMinutes", firstMinutes, "energyLevel", "LOW"),
                Map.of("title", "Review the selected material", "estimatedMinutes", 8, "energyLevel", "MEDIUM"),
                Map.of("title", "Write a short recap", "estimatedMinutes", 5, "energyLevel", "LOW"))));
        return json.writeValueAsString(Map.of("candidates", List.of(Map.of(
                "finishReason", "STOP", "content", Map.of("parts", List.of(Map.of("text", content)))))));
    }
    @Test void refinementUsesSanitizedTargetAndContextWithStructuredOutput() throws Exception {
        useMockKey();
        Task task=Task.builder().id(UUID.randomUUID()).title("Read TOPIK").description("Email help@private.test").resumeNote("Private stopping point must not leave Orbit").build();
        var step=com.orbit.entity.Subtask.builder().id(UUID.randomUUID()).title("Read passage, call 0901234567").estimatedMinutes(15).build();
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andExpect(request -> {
                String body=((org.springframework.mock.http.client.MockClientHttpRequest)request).getBodyAsString();
                assertThat(body).contains("MISSING_RESOURCE", "Read passage").doesNotContain("help@private.test","0901234567","secret@example.test","Private stopping point must not leave Orbit");
            }).andRespond(withSuccess(response("List the missing reading material",2),MediaType.APPLICATION_JSON));
        var result=service.refineStep(task,step,new com.orbit.dto.request.StepRefinementRequest(0L,
            com.orbit.dto.request.StepRefinementRequest.Reason.MISSING_RESOURCE,"Ask secret@example.test","en"));
        assertThat(result.isFallback()).isFalse(); assertThat(result.suggestedSubtasks()).hasSize(3);
        gemini.verify();
    }
    @Test void refinementTimeoutAndInvalidStarterReturnTargetSpecificFallback() throws Exception {
        useMockKey(); ReflectionTestUtils.setField(service,"timeoutMs",120L);
        Task task=Task.builder().id(UUID.randomUUID()).title("TOPIK").build();
        var step=com.orbit.entity.Subtask.builder().id(UUID.randomUUID()).title("Read the complete passage").estimatedMinutes(15).build();
        var request=new com.orbit.dto.request.StepRefinementRequest(0L,com.orbit.dto.request.StepRefinementRequest.Reason.UNCLEAR,"","en");
        var valid=withSuccess(response("Read",2),MediaType.APPLICATION_JSON);
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(http -> { try { Thread.sleep(350); } catch(InterruptedException cancelled) { Thread.currentThread().interrupt(); } return valid.createResponse(http); });
        long start=System.nanoTime();
        var result=service.refineStep(task,step,request);
        assertThat(result.isFallback()).isTrue();
        assertThat(result.suggestedSubtasks().get(0).title()).contains("result");
        assertThat(result.suggestedSubtasks().get(2).title()).contains(step.getTitle());
        assertThat(java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)).isLessThan(700);
        gemini.verify();
    }
    @Test void refinementRejectsFiveMinuteStarterInsteadOfSavingInvalidProviderOutput() throws Exception {
        useMockKey();
        Task task=Task.builder().id(UUID.randomUUID()).title("Write").build();
        var step=com.orbit.entity.Subtask.builder().id(UUID.randomUUID()).title("Write all sections").estimatedMinutes(15).build();
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
            .andRespond(withSuccess(response("Write",5),MediaType.APPLICATION_JSON));
        var result=service.refineStep(task,step,new com.orbit.dto.request.StepRefinementRequest(0L,com.orbit.dto.request.StepRefinementRequest.Reason.TOO_BIG,"","en"));
        assertThat(result.isFallback()).isTrue();
        assertThat(result.suggestedSubtasks().get(0).estimatedMinutes()).isBetween(1,4);
        assertThat(result.suggestedSubtasks().get(2).title()).contains("Write all sections");
    }
}
