package com.orbit.service;

import com.orbit.entity.User;
import com.orbit.repository.SubtaskRepository;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.time.*;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class WeeklyStepsServiceTest {
    final SubtaskRepository repo = mock(SubtaskRepository.class);
    final UUID owner = UUID.randomUUID();
    @BeforeEach void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            User.builder().id(owner).build(), null, java.util.List.of()));
    }
    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); }
    WeeklyStepsService at(String instant) { return new WeeklyStepsService(repo, Clock.fixed(Instant.parse(instant), ZoneOffset.UTC)); }
    @Test void vietnameseMondayStartsWhileUtcIsStillSunday() {
        var start=Instant.parse("2026-12-06T17:00:00Z"); var end=Instant.parse("2026-12-13T17:00:00Z");
        when(repo.countCompletedInPeriod(owner,start,end)).thenReturn(8L);
        var week=at("2026-12-06T17:01:00Z").currentWeek("Asia/Ho_Chi_Minh");
        assertThat(week.weekStart()).isEqualTo(LocalDate.of(2026,12,7));
        assertThat(week.weekEnd()).isEqualTo(LocalDate.of(2026,12,13));
        assertThat(week.completedSteps()).isEqualTo(8); verify(repo).countCompletedInPeriod(owner,start,end);
    }
    @Test void daylightSavingWeekIsNotAssumedToBe168Hours() {
        var start=Instant.parse("2026-03-02T05:00:00Z"); var end=Instant.parse("2026-03-09T04:00:00Z");
        at("2026-03-08T16:00:00Z").currentWeek("America/New_York");
        verify(repo).countCompletedInPeriod(owner,start,end); assertThat(Duration.between(start,end).toHours()).isEqualTo(167);
    }
    @Test void weekCanCrossYearAndBadZoneDoesNotQueryRepository() {
        var service=at("2027-01-01T12:00:00Z");
        assertThat(service.currentWeek("UTC").weekStart()).isEqualTo(LocalDate.of(2026,12,28));
        clearInvocations(repo);
        assertThatThrownBy(()->service.currentWeek("not-a-zone")).isInstanceOf(com.orbit.exception.InvalidInputException.class);
        verifyNoInteractions(repo);
    }
    @Test void unauthenticatedRequestCannotCountAnyAccount() {
        SecurityContextHolder.clearContext();
        assertThatThrownBy(()->at("2026-12-07T12:00:00Z").currentWeek("UTC"))
            .isInstanceOf(org.springframework.security.authentication.AuthenticationCredentialsNotFoundException.class);
        verifyNoInteractions(repo);
    }
}
