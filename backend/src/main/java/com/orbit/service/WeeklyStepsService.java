package com.orbit.service;

import com.orbit.dto.response.WeeklyStepsResponse;
import com.orbit.exception.InvalidInputException;
import com.orbit.repository.SubtaskRepository;
import com.orbit.security.CurrentAccount;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.temporal.TemporalAdjusters;

@Service
public class WeeklyStepsService {
    private final SubtaskRepository subtasks;
    private final Clock clock;
    @Autowired
    public WeeklyStepsService(SubtaskRepository subtasks) { this(subtasks, Clock.systemUTC()); }
    public WeeklyStepsService(SubtaskRepository subtasks, Clock clock) { this.subtasks = subtasks; this.clock = clock; }

    @Transactional(readOnly = true)
    public WeeklyStepsResponse currentWeek(String timeZone) {
        var owner = CurrentAccount.require().getId();
        final ZoneId zone;
        try { zone = ZoneId.of(timeZone.trim()); }
        catch (DateTimeException | NullPointerException invalid) {
            throw new InvalidInputException("Múi giờ chưa hợp lệ. Hãy kiểm tra cài đặt thiết bị.");
        }
        LocalDate monday = LocalDate.now(clock.withZone(zone)).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        long total = subtasks.countCompletedInPeriod(owner, monday.atStartOfDay(zone).toInstant(),
            monday.plusWeeks(1).atStartOfDay(zone).toInstant());
        return new WeeklyStepsResponse(monday, monday.plusDays(6), zone.getId(), total);
    }
}
