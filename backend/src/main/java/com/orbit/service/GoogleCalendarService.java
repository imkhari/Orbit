package com.orbit.service;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.orbit.entity.CalendarConnection;
import com.orbit.entity.Task;
import com.orbit.exception.RegistrationException;
import com.orbit.repository.CalendarConnectionRepository;
import com.orbit.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientResponseException;

@Service
@RequiredArgsConstructor
public class GoogleCalendarService {
    public record Status(boolean available, boolean connected, boolean requiresReconnect, Instant lastSyncedAt) {}
    private final GoogleClient google;
    private final CalendarConnectionRepository connections;
    private final TaskRepository tasks;
    private final TransactionTemplate transactions;

    public Status status(UUID owner) {
        var connection = connections.findById(owner).orElse(null);
        return new Status(google.ready(true), connection != null && connection.getEncryptedRefreshToken() != null,
            connection != null && connection.isRequiresReconnect(), connection == null ? null : connection.getLastSyncedAt());
    }

    public synchronized void connect(UUID owner, String subject, String accessToken, String refreshToken) {
        var connection = connections.findById(owner).orElseGet(CalendarConnection::new);
        if (!subject.equals(connection.getGoogleSubject()) || connection.getCalendarId().isBlank()) {
            connection.setCalendarId(google.createCalendar(accessToken));
            connection.setLastSyncedAt(null);
        }
        if (connection.getCalendarId().isBlank()) throw new RegistrationException("Google could not create the Orbit calendar.");
        connection.setUserId(owner);
        connection.setGoogleSubject(subject);
        connection.setEncryptedRefreshToken(google.encrypt(refreshToken));
        connection.setRequiresReconnect(false);
        connections.save(connection);
    }

    public synchronized void disconnect(UUID owner) {
        connections.findById(owner).ifPresent(connection -> {
            connection.setEncryptedRefreshToken(null);
            connection.setRequiresReconnect(false);
            connections.save(connection);
        });
    }

    @Scheduled(fixedDelayString = "${orbit.google.sync-interval-ms:60000}")
    public void syncConnectedAccounts() {
        if (!google.ready(true)) return;
        for (var connection : connections.findByEncryptedRefreshTokenIsNotNullAndRequiresReconnectFalse()) {
            try {
                sync(connection.getUserId());
            } catch (RuntimeException ignored) {
                // Keep the previous sync timestamp so the next pass can retry.
            }
        }
    }

    public synchronized Status sync(UUID owner) {
        var connection = connections.findById(owner).orElse(null);
        if (!google.ready(true) || connection == null || connection.getEncryptedRefreshToken() == null
            || connection.isRequiresReconnect()) return status(owner);
        try {
            String token = google.refresh(google.decrypt(connection.getEncryptedRefreshToken())).path("access_token").asText();
            reconcile(owner, connection.getCalendarId(), token);
            connection.setLastSyncedAt(Instant.now());
            connections.save(connection);
            return status(owner);
        } catch (RestClientResponseException error) {
            int code = error.getStatusCode().value();
            if ((code == 400 && error.getResponseBodyAsString().contains("invalid_grant"))
                || code == 401 || code == 403 || code == 404) {
                if (code == 404) connection.setCalendarId("");
                connection.setRequiresReconnect(true);
                connections.save(connection);
                return status(owner);
            }
            throw new RegistrationException("Google Calendar could not sync. Try again shortly.");
        } catch (RuntimeException error) {
            throw new RegistrationException("Google Calendar could not sync. Try again shortly.");
        }
    }

    private void reconcile(UUID owner, String calendarId, String token) {
        Map<UUID, JsonNode> events = new HashMap<>();
        Set<String> usedIds = new HashSet<>();
        String page = null;
        do {
            JsonNode response = google.events(token, calendarId, page);
            for (JsonNode event : response.path("items")) {
                String id = event.path("id").asText();
                usedIds.add(id);
                var data = event.path("extendedProperties").path("private");
                if (!owner.toString().equals(data.path("orbitOwner").asText()) || !event.hasNonNull("etag")
                    || "cancelled".equals(event.path("status").asText())) continue;
                try {
                    UUID taskId = UUID.fromString(data.path("orbitTask").asText());
                    if (id.startsWith(eventPrefix(taskId))) events.putIfAbsent(taskId, event);
                } catch (IllegalArgumentException ignored) {
                    // An unrelated or malformed event never changes Orbit data.
                }
            }
            page = response.hasNonNull("nextPageToken") ? response.path("nextPageToken").asText() : null;
        } while (page != null);

        for (Task task : tasks.findByUserId(owner)) {
            var event = events.remove(task.getId());
            if (task.getDeadline() == null) {
                if (event != null) remove(token, calendarId, event);
                continue;
            }
            syncTask(owner, calendarId, token, task, event, usedIds);
        }
        for (JsonNode orphaned : events.values()) remove(token, calendarId, orphaned);
    }

    private void syncTask(UUID owner, String calendarId, String token, Task task, JsonNode event, Set<String> usedIds) {
        var deadline = task.getDeadline().truncatedTo(ChronoUnit.SECONDS);
        var minutes = Objects.requireNonNullElse(task.getEstimatedMinutes(), 15);
        if (event != null && event.path("end").hasNonNull("dateTime")) {
            var remote = OffsetDateTime.parse(event.path("end").path("dateTime").asText()).toInstant().truncatedTo(ChronoUnit.SECONDS);
            var data = event.path("extendedProperties").path("private");
            var lastSynced = Instant.parse(data.path("orbitDeadline").asText());
            var remoteEdited = Instant.parse(event.path("updated").asText());
            var localEdited = Objects.requireNonNullElse(task.getDeadlineUpdatedAt(), task.getCreatedAt());
            if (!remote.equals(lastSynced) && !remote.equals(deadline)
                && (deadline.equals(lastSynced) || remoteEdited.isAfter(localEdited))) {
                int changed = transactions.execute(status -> tasks.applyCalendarDeadline(task.getId(), owner,
                    task.getDeadline(), remote, remoteEdited));
                if (changed == 0) return;
                deadline = remote;
            }
            var start = event.path("start").path("dateTime").asText();
            if (remote.equals(deadline) && deadline.equals(lastSynced) && event.path("summary").asText().equals(task.getTitle())
                && !start.isBlank() && OffsetDateTime.parse(start).toInstant().equals(deadline.minusSeconds(minutes * 60L))) return;
        }

        String id = event == null ? eventPrefix(task.getId()) : event.path("id").asText();
        if (event == null) {
            int revision = 0;
            String prefix = id;
            while (usedIds.contains(id)) id = prefix + Integer.toString(++revision, 32);
        }
        var body = new HashMap<String, Object>();
        if (event == null) {
            body.put("id", id);
            body.put("colorId", "7");
            body.put("reminders", Map.of("useDefault", false, "overrides", java.util.List.of(Map.of("method", "popup", "minutes", 30))));
        }
        body.put("summary", task.getTitle());
        body.put("start", Map.of("dateTime", deadline.minusSeconds(minutes * 60L).toString()));
        body.put("end", Map.of("dateTime", deadline.toString()));
        body.put("extendedProperties", Map.of("private", Map.of("orbitOwner", owner.toString(),
            "orbitTask", task.getId().toString(), "orbitDeadline", deadline.toString())));
        try {
            google.writeEvent(token, calendarId, id, event == null ? null : event.path("etag").asText(), body);
        } catch (RestClientResponseException error) {
            // The next listing resolves events concurrently moved, removed or inserted.
            int code = error.getStatusCode().value();
            if (code == 409 || code == 410 || code == 412 || (event != null && code == 404)) return;
            throw error;
        }
    }

    private String eventPrefix(UUID id) {
        return "orbit" + id.toString().replace("-", "");
    }

    private void remove(String token, String calendarId, JsonNode event) {
        google.deleteEvent(token, calendarId, event.path("id").asText(), event.path("etag").asText());
    }
}
