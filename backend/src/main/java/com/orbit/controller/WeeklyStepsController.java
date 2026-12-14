package com.orbit.controller;

import com.orbit.dto.response.ApiResponse;
import com.orbit.dto.response.WeeklyStepsResponse;
import com.orbit.service.WeeklyStepsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users/me/progress")
@RequiredArgsConstructor
public class WeeklyStepsController {
    private final WeeklyStepsService service;
    @GetMapping("/weekly-steps")
    public ResponseEntity<ApiResponse<WeeklyStepsResponse>> weekly(
            @RequestHeader(value = "X-Timezone-Offset", defaultValue = "UTC") String timeZone) {
        return ResponseEntity.ok(ApiResponse.ok(service.currentWeek(timeZone), "Tiến bộ tuần này."));
    }
}
