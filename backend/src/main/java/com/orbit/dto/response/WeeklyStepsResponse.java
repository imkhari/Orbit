package com.orbit.dto.response;

import java.time.LocalDate;

public record WeeklyStepsResponse(LocalDate weekStart, LocalDate weekEnd, String timeZone, long completedSteps) {}
