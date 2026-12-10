package com.orbit.security;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.http.HttpMethod;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("sqlite")
class TaskMutationIntegrationTest {
    private static final Path DATABASE;
    static { try { DATABASE = Files.createTempFile("orbit-task-mutations-", ".sqlite"); }
        catch (Exception e) { throw new IllegalStateException(e); } }
    @DynamicPropertySource static void configure(DynamicPropertyRegistry p) {
        String postgres = System.getProperty("orbit.test.postgres-url");
        if (postgres == null) p.add("spring.datasource.url", () -> "jdbc:sqlite:" + DATABASE + "?foreign_keys=on&busy_timeout=5000");
        else {
            p.add("spring.datasource.url", () -> postgres); p.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
            p.add("spring.datasource.username", () -> "orbit_test"); p.add("spring.datasource.password", () -> "");
            p.add("spring.datasource.hikari.maximum-pool-size", () -> 5);
            p.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
            p.add("spring.jpa.hibernate.ddl-auto", () -> "validate"); p.add("spring.flyway.enabled", () -> true);
            p.add("orbit.database.initialize-local-indexes", () -> false);
        }
        p.add("orbit.auth.rate-limit-enabled", () -> false); p.add("orbit.demo.anonymous", () -> false);
        p.add("orbit.demo.seed", () -> false); p.add("orbit.google.client-id", () -> "");
        p.add("orbit.ai.gemini.api-key", () -> "demo_key");
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    @Autowired com.orbit.repository.SubtaskRepository stepRows;
    record Account(String id, String access) {}
    MvcResult call(String method, String path, Account account, Object body) throws Exception {
        var request = request(HttpMethod.valueOf(method), "/api/v1" + path).contentType("application/json");
        if (account != null) request.header("Authorization", "Bearer " + account.access());
        if (body != null) request.content(json.writeValueAsBytes(body));
        return mvc.perform(request).andReturn();
    }
    JsonNode data(MvcResult result, int expected) throws Exception {
        assertThat(result.getResponse().getStatus()).as("HTTP response").isEqualTo(expected);
        return json.readTree(result.getResponse().getContentAsByteArray()).path("data");
    }
    Account account() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        data(call("POST", "/auth/register", null, Map.of("email", email, "password", "password123", "displayName", "Test User")),201);
        var auth = data(call("POST", "/auth/login", null, Map.of("email",email,"password","password123")),200);
        return new Account(auth.path("user").path("id").asText(),auth.path("accessToken").asText());
    }
    JsonNode task(Account owner) throws Exception { return data(call("POST", "/tasks", owner, Map.of("title", "Test task")),201); }
    JsonNode mutate(Account owner, String id, Map<String,Object> mutation, int expected) throws Exception {
        return data(call("POST", "/tasks/" + id + "/mutations", owner, mutation),expected);
    }
    Map<String,Object> command(String key, long version, String kind, String field, Object value) {
        return Map.of("key", key, "expectedVersion", version, "kind", kind, field, value);
    }
    @Test void bulkAcceptsTwentyAndRejectsTwentyOneWithoutReplacingExistingSteps() throws Exception {
        var owner=account(); String id=task(owner).path("id").asText();
        var valid=Map.of("subtasks",List.of(Map.of("title","A small step","estimatedMinutes",20)));
        var saved=data(call("POST","/tasks/"+id+"/subtasks/bulk",owner,valid),201);
        assertThat(saved.path("subtasks").get(0).path("estimatedMinutes").asInt()).isEqualTo(20);
        for(int duration:new int[]{21,120,0,-1}) {
            data(call("POST","/tasks/"+id+"/subtasks/bulk",owner,Map.of("subtasks",List.of(Map.of("title","Invalid step","estimatedMinutes",duration)))),400);
        }
        var after=data(call("GET","/tasks/"+id,owner,null),200);
        assertThat(after.path("subtasks").size()).isEqualTo(1);
        assertThat(after.path("subtasks").get(0).path("title").asText()).isEqualTo("A small step");
    }
    @Test void replayReturnsOriginalReceiptWithoutOverwritingLaterEdits() throws Exception {
        var owner=account(); String id=task(owner).path("id").asText();
        var operation=command("edit-key",0,"UPDATE","update",Map.of("title","First edit"));
        var first=mutate(owner,id,operation,200);
        assertThat(first.path("syncVersion").asLong()).isEqualTo(1);
        var newer=data(call("PUT","/tasks/"+id,owner,Map.of("title","Newer device edit")),200);
        assertThat(newer.path("syncVersion").asLong()).isEqualTo(2);
        assertThat(mutate(owner,id,operation,200)).isEqualTo(first);
        assertThat(data(call("GET","/tasks/"+id,owner,null),200).path("title").asText()).isEqualTo("Newer device edit");
        mutate(owner,id,command("edit-key",0,"UPDATE","update",Map.of("title","Reused key")),400);
    }
    @Test void staleVersionAndReplacedChecklistRequireExplicitReview() throws Exception {
        var owner=account(); String id=task(owner).path("id").asText();
        data(call("PUT","/tasks/"+id,owner,Map.of("title","Remote edit")),200);
        var stale=mutate(owner,id,command("stale",0,"UPDATE","update",Map.of("title","Local edit")),409);
        assertThat(stale.path("code").asText()).isEqualTo("STALE_VERSION");
        assertThat(stale.path("task").path("title").asText()).isEqualTo("Remote edit");
        mutate(owner,id,command("stale",1,"UPDATE","update",Map.of("title","Local edit")),200);
        var unknown=Map.<String,Object>of("key","missing-step","expectedVersion",2,"kind","SUBTASK","subtaskId",UUID.randomUUID().toString(),"completed",true);
        assertThat(mutate(owner,id,unknown,409).path("code").asText()).isEqualTo("CHECKLIST_CHANGED");
        assertThat(data(call("GET","/tasks/"+id,owner,null),200).path("syncVersion").asLong()).isEqualTo(2);
    }
    @Test void desiredChecklistStateAndReplayNeverToggleBackOrDuplicateXp() throws Exception {
        var owner=account(); String id=task(owner).path("id").asText();
        int before=data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt();
        var bulk=data(call("POST","/tasks/"+id+"/subtasks/bulk",owner,Map.of("subtasks",List.of(Map.of("title","Open file","estimatedMinutes",3)))),201);
        String step=bulk.path("subtasks").get(0).path("id").asText();
        var mark=Map.<String,Object>of("key","mark-once","expectedVersion",1,"kind","SUBTASK","subtaskId",step,"completed",true);
        var saved=mutate(owner,id,mark,200); assertThat(saved.path("syncVersion").asLong()).isEqualTo(2);
        assertThat(mutate(owner,id,mark,200).path("subtasks").get(0).path("isCompleted").asBoolean()).isTrue();
        mutate(owner,id,Map.of("key","same-state","expectedVersion",2,"kind","SUBTASK","subtaskId",step,"completed",true),200);
        mutate(owner,id,Map.of("key","uncheck","expectedVersion",2,"kind","SUBTASK","subtaskId",step,"completed",false),200);
        mutate(owner,id,Map.of("key","check-again","expectedVersion",3,"kind","SUBTASK","subtaskId",step,"completed",true),200);
        assertThat(data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt()).isEqualTo(before+5);
    }
    @Test void deletedTasksCannotBeResurrectedAndAccountsCannotReplayOthersCommands() throws Exception {
        var owner=account(); var other=account(); String id=task(owner).path("id").asText();
        var operation=command("delete-wins",0,"UPDATE","update",Map.of("title","Edit"));
        mutate(other,id,operation,404); mutate(owner,id,operation,200);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM task_mutations WHERE owner_id = ?", Integer.class, owner.id())).isEqualTo(1);
        data(call("DELETE","/tasks/"+id,owner,null),200);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM task_mutations WHERE owner_id = ?", Integer.class, owner.id())).isZero();
        mutate(owner,id,operation,404);
        assertThat(data(call("GET","/tasks",owner,null),200).size()).isZero();
        String second=task(other).path("id").asText(); mutate(other,second,operation,200);
    }
    @Test void wipConflictDoesNotConsumeMutationKeyAndCanRetryAfterActiveTaskIsReleased() throws Exception {
        var owner=account(); String first=task(owner).path("id").asText(), second=task(owner).path("id").asText();
        data(call("PATCH","/tasks/"+first+"/status",owner,Map.of("status","DOING")),200);
        var operation=command("start-offline",0,"STATUS","status","DOING");
        assertThat(mutate(owner,second,operation,409).path("rule").asText()).isEqualTo("SINGLE_TASK_WIP_LIMIT");
        data(call("PATCH","/tasks/"+first+"/status",owner,Map.of("status","TODO")),200);
        assertThat(mutate(owner,second,operation,200).path("status").asText()).isEqualTo("DOING");
    }
    List<Integer> concurrent(Account owner, List<String> ids, List<Map<String,Object>> operations) throws Exception {
        var pool=Executors.newFixedThreadPool(2);
        try {
            var start=new CountDownLatch(1); List<Future<Integer>> results=new ArrayList<>();
            for(int i=0;i<2;i++) { final int index=i; results.add(pool.submit(() -> { start.await();
                return call("POST","/tasks/"+ids.get(index)+"/mutations",owner,operations.get(index)).getResponse().getStatus(); })); }
            start.countDown(); return List.of(results.get(0).get(10,TimeUnit.SECONDS),results.get(1).get(10,TimeUnit.SECONDS));
        } finally { pool.shutdownNow(); }
    }
    @Test void concurrentReplayAndSeparateCompletionsAwardExactlyOncePerTask() throws Exception {
        var owner=account(); String first=task(owner).path("id").asText();
        int before=data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt();
        var done=command("same-completion",0,"STATUS","status","DONE");
        assertThat(concurrent(owner,List.of(first,first),List.of(done,done))).containsExactly(200,200);
        assertThat(data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt()).isEqualTo(before+10);
        String second=task(owner).path("id").asText(), third=task(owner).path("id").asText();
        assertThat(concurrent(owner,List.of(second,third),List.of(command("second",0,"STATUS","status","DONE"),command("third",0,"STATUS","status","DONE"))))
            .containsExactly(200,200);
        assertThat(data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt()).isEqualTo(before+30);
    }
    JsonNode refinementTask(Account owner) throws Exception {
        String id=task(owner).path("id").asText();
        data(call("POST","/tasks/"+id+"/subtasks/bulk",owner,Map.of("subtasks",List.of(
            Map.of("title","Already done","estimatedMinutes",2,"isCompleted",true,"stepOrder",1),
            Map.of("title","Read a TOPIK passage","estimatedMinutes",15,"stepOrder",2),
            Map.of("title","Later step","estimatedMinutes",5,"stepOrder",3)))),201);
        return data(call("GET","/tasks/"+id,owner,null),200);
    }
    Map<String,Object> refinement(String key,long version) {
        return Map.of("key",key,"expectedVersion",version,"steps",List.of(
            Map.of("title","Open selected material","estimatedMinutes",2,"energyLevel","LOW"),
            Map.of("title","Read and answer all remaining questions","estimatedMinutes",12,"energyLevel","MEDIUM")));
    }
    String refinementPath(JsonNode task) {
        return "/tasks/"+task.path("id").asText()+"/subtasks/"+task.path("subtasks").get(1).path("id").asText()+"/refinement";
    }
    @Test void refinementPreviewIsReadOnlyAndFallbackKeepsOriginalOutcome() throws Exception {
        var owner=account(); var task=refinementTask(owner); String path=refinementPath(task);
        assertThat(data(call("POST",path+"/check",owner,refinement("not-applied",1)),200).isNull()).isTrue();
        for(String reason:List.of("TOO_BIG","UNCLEAR","MISSING_RESOURCE")) {
            var preview=data(call("POST",path+"/preview",owner,Map.of("expectedVersion",1,"reason",reason,"language","en","context","Only my existing material")),200);
            assertThat(preview.path("isFallback").asBoolean()).isTrue();
            assertThat(preview.path("suggestedSubtasks").size()).isBetween(2,3);
            assertThat(preview.path("suggestedSubtasks").get(0).path("estimatedMinutes").asInt()).isBetween(1,4);
            assertThat(preview.path("suggestedSubtasks").get(2).path("title").asText()).contains("Read a TOPIK passage");
        }
        assertThat(data(call("GET","/tasks/"+task.path("id").asText(),owner,null),200)).isEqualTo(task);
    }
    @Test void refinementPreservesOtherStepsXpAndStatusAndReplaysLostAck() throws Exception {
        var owner=account(); var task=refinementTask(owner); String path=refinementPath(task);
        int xp=data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt();
        var command=refinement("refinement-retry",1);
        var first=data(call("POST",path+"/apply",owner,command),200);
        var saved=first.path("task");
        assertThat(data(call("POST",path+"/check",owner,command),200)).isEqualTo(first);
        assertThat(saved.path("subtasks").size()).isEqualTo(4);
        assertThat(saved.path("syncVersion").asLong()).isEqualTo(2);
        assertThat(saved.path("status")).isEqualTo(task.path("status"));
        for(int index:List.of(0,2)) {
            String id=task.path("subtasks").get(index).path("id").asText();
            var kept=java.util.stream.StreamSupport.stream(saved.path("subtasks").spliterator(),false)
                .filter(s->s.path("id").asText().equals(id)).findFirst().orElseThrow();
            assertThat(kept.path("title")).isEqualTo(task.path("subtasks").get(index).path("title"));
            assertThat(kept.path("completedAt")).isEqualTo(task.path("subtasks").get(index).path("completedAt"));
            assertThat(kept.path("isCompleted")).isEqualTo(task.path("subtasks").get(index).path("isCompleted"));
        }
        var ordered=java.util.stream.StreamSupport.stream(saved.path("subtasks").spliterator(),false)
            .mapToInt(s->s.path("stepOrder").asInt()).sorted().toArray();
        assertThat(ordered).containsExactly(1,2,3,4);
        assertThat(data(call("POST",path+"/apply",owner,command),200)).isEqualTo(first);
        assertThat(data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt()).isEqualTo(xp);
        data(call("POST",path+"/apply",owner,refinement("refinement-retry",2)),400);
        data(call("PUT","/tasks/"+task.path("id").asText(),owner,Map.of("title","Later edit")),200);
        assertThat(data(call("POST",path+"/apply",owner,command),200)).isEqualTo(first);
        assertThat(data(call("GET","/tasks/"+task.path("id").asText(),owner,null),200).path("title").asText()).isEqualTo("Later edit");
    }
    @Test void refinementRejectsForeignOwnersStepsStaleVersionsAndCompletedTargets() throws Exception {
        var owner=account(); var stranger=account(); var task=refinementTask(owner); String path=refinementPath(task);
        data(call("POST",path+"/apply",stranger,refinement("foreign",1)),404);
        data(call("POST",path+"/check",stranger,refinement("foreign",1)),404);
        data(call("POST",path+"/preview",stranger,Map.of("expectedVersion",1,"reason","UNCLEAR")),404);
        data(call("POST",path+"/apply",owner,refinement("stale",0)),409);
        String missing="/tasks/"+task.path("id").asText()+"/subtasks/"+UUID.randomUUID()+"/refinement/apply";
        data(call("POST",missing,owner,refinement("missing",1)),409);
        String done="/tasks/"+task.path("id").asText()+"/subtasks/"+task.path("subtasks").get(0).path("id").asText()+"/refinement/apply";
        data(call("POST",done,owner,refinement("done",1)),409);
        assertThat(data(call("GET","/tasks/"+task.path("id").asText(),owner,null),200)).isEqualTo(task);
    }
    @Test void refinementValidationAndDeletedTaskNeverResurrectData() throws Exception {
        var owner=account(); var task=refinementTask(owner); String path=refinementPath(task);
        for(int minutes:List.of(0,5,21)) {
            var invalid=Map.of("key","invalid-"+minutes,"expectedVersion",1,"steps",List.of(
                Map.of("title","First","estimatedMinutes",minutes,"energyLevel","LOW"),
                Map.of("title","Rest","estimatedMinutes",10,"energyLevel","LOW")));
            data(call("POST",path+"/apply",owner,invalid),400);
        }
        data(call("POST",path+"/apply",owner,refinement("valid-after-invalid",1)),200);
        data(call("DELETE","/tasks/"+task.path("id").asText(),owner,null),200);
        data(call("POST",path+"/apply",owner,refinement("valid-after-invalid",1)),404);
    }
    JsonNode weekly(Account owner) throws Exception { return data(call("GET","/users/me/progress/weekly-steps",owner,null),200); }
    @Test void weeklyStepsCountsOwnedCurrentCompletedRowsAndDoesNotDoubleCountRetries() throws Exception {
        var owner=account(); var stranger=account();
        String id=task(owner).path("id").asText();
        var saved=data(call("POST","/tasks/"+id+"/subtasks/bulk",owner,Map.of("subtasks",List.of(
            Map.of("title","First","estimatedMinutes",2),Map.of("title","Second","estimatedMinutes",3)))),201);
        String step=saved.path("subtasks").get(0).path("id").asText();
        assertThat(weekly(owner).path("completedSteps").asInt()).isZero();
        var op=Map.<String,Object>of("key","weekly-done","expectedVersion",1,"kind","SUBTASK","subtaskId",step,"completed",true);
        mutate(owner,id,op,200); mutate(owner,id,op,200);
        assertThat(weekly(owner).path("completedSteps").asInt()).isEqualTo(1);
        assertThat(weekly(stranger).path("completedSteps").asInt()).isZero();
        mutate(owner,id,Map.of("key","weekly-undo","expectedVersion",2,"kind","SUBTASK","subtaskId",step,"completed",false),200);
        assertThat(weekly(owner).path("completedSteps").asInt()).isZero();
        mutate(owner,id,Map.of("key","weekly-redo","expectedVersion",3,"kind","SUBTASK","subtaskId",step,"completed",true),200);
        assertThat(weekly(owner).path("completedSteps").asInt()).isEqualTo(1);
        data(call("DELETE","/tasks/"+id,owner,null),200);
        assertThat(weekly(owner).path("completedSteps").asInt()).isZero();
    }
    @Test void weeklyStepsUsesHalfOpenBoundariesAndIgnoresUndoneOrMissingDates() throws Exception {
        var owner=account(); String id=task(owner).path("id").asText();
        var saved=data(call("POST","/tasks/"+id+"/subtasks/bulk",owner,Map.of("subtasks",List.of(
            Map.of("title","Boundary","estimatedMinutes",2)))),201);
        String step=saved.path("subtasks").get(0).path("id").asText();
        java.time.LocalDate monday=java.time.LocalDate.parse(weekly(owner).path("weekStart").asText());
        var start=monday.atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
        for(var stamp:List.of(start.minusMillis(1),start,start.plusSeconds(7*86400L).minusMillis(1),start.plusSeconds(7*86400L))) {
            setWeeklyFixture(step, true, stamp);
            int expected=stamp.isBefore(start)||!stamp.isBefore(start.plusSeconds(7*86400L))?0:1;
            assertThat(weekly(owner).path("completedSteps").asInt()).isEqualTo(expected);
        }
        setWeeklyFixture(step, false, start);
        assertThat(weekly(owner).path("completedSteps").asInt()).isZero();
        setWeeklyFixture(step, true, null);
        assertThat(weekly(owner).path("completedSteps").asInt()).isZero();
        data(call("GET","/users/me/progress/weekly-steps",null,null),401);
    }
    void setWeeklyFixture(String id, boolean completed, java.time.Instant at) {
        new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(status -> {
            var row = stepRows.findById(UUID.fromString(id)).orElseThrow();
            row.setIsCompleted(completed); row.setCompletedAt(at); stepRows.saveAndFlush(row);
        });
    }
    @Test void resumeNoteIsSeparateOptionalOwnedAndCanBeCleared() throws Exception {
        var owner=account(); var stranger=account(); String id=task(owner).path("id").asText();
        var before=data(call("GET","/tasks/"+id,owner,null),200);
        int xp=data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt();
        var saved=mutate(owner,id,command("note-save",0,"UPDATE","update",Map.of("resumeNote","  Đã viết ý 1. Lần tới thêm ví dụ cho ý 2.  ")),200);
        assertThat(saved.path("resumeNote").asText()).isEqualTo("Đã viết ý 1. Lần tới thêm ví dụ cho ý 2.");
        assertThat(saved.path("title")).isEqualTo(before.path("title"));
        assertThat(saved.path("description")).isEqualTo(before.path("description"));
        assertThat(saved.path("subtasks")).isEqualTo(before.path("subtasks"));
        assertThat(saved.path("status")).isEqualTo(before.path("status"));
        data(call("PUT","/tasks/"+id,stranger,Map.of("resumeNote","Foreign")),404);
        var updated=data(call("PUT","/tasks/"+id,owner,Map.of("description","Task notes remain separate")),200);
        assertThat(updated.path("resumeNote")).isEqualTo(saved.path("resumeNote"));
        var nullUpdate=new java.util.HashMap<String,Object>();nullUpdate.put("resumeNote",null);
        assertThat(data(call("PUT","/tasks/"+id,owner,nullUpdate),200).path("resumeNote")).isEqualTo(saved.path("resumeNote"));
        assertThat(data(call("PUT","/tasks/"+id,owner,Map.of("resumeNote"," \n ")),200).path("resumeNote").isNull()).isTrue();
        assertThat(data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt()).isEqualTo(xp);
    }
    @Test void resumeNoteReplayConflictAndLengthGuardKeepUserContent() throws Exception {
        var owner=account();String id=task(owner).path("id").asText();
        var op=command("note-stable",0,"UPDATE","update",Map.of("resumeNote","Continue at section 2"));
        var first=mutate(owner,id,op,200);assertThat(mutate(owner,id,op,200)).isEqualTo(first);
        mutate(owner,id,command("note-stale",0,"UPDATE","update",Map.of("resumeNote","Stale")),409);
        data(call("PUT","/tasks/"+id,owner,Map.of("resumeNote","x".repeat(1001))),400);
        mutate(owner,id,command("note-too-long",1,"UPDATE","update",Map.of("resumeNote","x".repeat(1001))),400);
        assertThat(data(call("GET","/tasks/"+id,owner,null),200).path("resumeNote").asText()).isEqualTo("Continue at section 2");
        assertThat(data(call("PUT","/tasks/"+id,owner,Map.of("resumeNote","x".repeat(1000))),200).path("resumeNote").asText()).hasSize(1000);
    }
    @Test void legacyUpdateReceiptHashAndResultRemainCompatibleWithNewOptionalField() throws Exception {
        var owner=account();String id=task(owner).path("id").asText();
        var body=command("legacy-note-compatible",0,"UPDATE","update",Map.of("title","Legacy result"));
        var request=json.convertValue(body,com.orbit.dto.request.TaskMutationRequest.class);
        String canonical=json.writeValueAsString(request);
        assertThat(canonical).doesNotContain("resumeNote");
        var legacyResult=(com.fasterxml.jackson.databind.node.ObjectNode)data(call("PUT","/tasks/"+id,owner,Map.of("title","Legacy result")),200);
        legacyResult.remove("resumeNote");
        String hash=com.orbit.service.AuthSessionService.hash(id+":"+canonical);
        jdbc.update("insert into task_mutations (owner_id,mutation_key,task_id,payload_hash,result_json) values (?,?,?,?,?)",
            owner.id(),"legacy-note-compatible",id,hash,json.writeValueAsString(legacyResult));
        var replay=mutate(owner,id,body,200);
        assertThat(replay.path("title").asText()).isEqualTo("Legacy result");
        assertThat(replay.path("syncVersion").asLong()).isEqualTo(1);
        assertThat(replay.path("resumeNote").isNull()).isTrue();
        assertThat(data(call("GET","/tasks/"+id,owner,null),200).path("syncVersion").asLong()).isEqualTo(1);
    }
    @Test void bulkSavePreservesExistingSubtaskTimestampsAndXpFlag() throws Exception {
        var owner=account();
        String id=task(owner).path("id").asText();
        int initialXp=data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt();
        var created=data(call("POST","/tasks/"+id+"/subtasks/bulk",owner,Map.of("subtasks",List.of(
            Map.of("title","Step 1","estimatedMinutes",4,"stepOrder",1),
            Map.of("title","Step 2","estimatedMinutes",5,"stepOrder",2)))),201);
        String step1Id=created.path("subtasks").get(0).path("id").asText();
        String step2Id=created.path("subtasks").get(1).path("id").asText();
        data(call("PATCH","/tasks/"+id+"/subtasks/"+step1Id+"/toggle",owner,null),200);
        data(call("PATCH","/tasks/"+id+"/subtasks/"+step2Id+"/toggle",owner,null),200);
        assertThat(data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt()).isEqualTo(initialXp+10);

        java.time.LocalDate monday=java.time.LocalDate.parse(weekly(owner).path("weekStart").asText());
        java.time.Instant lastWeek=monday.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().minusSeconds(3*86400L);
        setWeeklyFixture(step1Id, true, lastWeek);
        data(call("PATCH","/tasks/"+id+"/subtasks/"+step2Id+"/toggle",owner,null),200);
        assertThat(weekly(owner).path("completedSteps").asInt()).isZero();

        var updated=data(call("POST","/tasks/"+id+"/subtasks/bulk",owner,Map.of("subtasks",List.of(
            Map.of("id",step1Id,"title","Step 1 updated","estimatedMinutes",4,"stepOrder",1,"isCompleted",true),
            Map.of("id",step2Id,"title","Step 2","estimatedMinutes",5,"stepOrder",2,"isCompleted",false),
            Map.of("title","Step 3 new","estimatedMinutes",6,"stepOrder",3,"isCompleted",false)))),201);
        assertThat(updated.path("subtasks").size()).isEqualTo(3);
        assertThat(updated.path("subtasks").get(0).path("id").asText()).isEqualTo(step1Id);
        assertThat(java.time.Instant.parse(updated.path("subtasks").get(0).path("completedAt").asText())).isEqualTo(lastWeek);
        assertThat(weekly(owner).path("completedSteps").asInt()).isZero();

        data(call("PATCH","/tasks/"+id+"/subtasks/"+step2Id+"/toggle",owner,null),200);
        assertThat(data(call("GET","/users/me/streak",owner,null),200).path("totalXp").asInt()).isEqualTo(initialXp+10);
        assertThat(weekly(owner).path("completedSteps").asInt()).isEqualTo(1);
    }
}
