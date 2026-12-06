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
}
