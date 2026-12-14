package com.orbit.controller;

import com.orbit.dto.request.*;
import com.orbit.dto.response.*;
import com.orbit.service.StepRefinementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tasks/{taskId}/subtasks/{stepId}/refinement")
@RequiredArgsConstructor
public class StepRefinementController {
    private final StepRefinementService service;
    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<AIDecomposeResponse>> preview(@PathVariable UUID taskId,
            @PathVariable UUID stepId, @Valid @RequestBody StepRefinementRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(service.preview(taskId, stepId, request), "Bạn có thể xem và chỉnh gợi ý trước khi lưu."));
    }
    @PostMapping("/apply")
    public ResponseEntity<ApiResponse<StepRefinementResponse>> apply(@PathVariable UUID taskId,
            @PathVariable UUID stepId, @Valid @RequestBody ApplyStepRefinementRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(service.apply(taskId, stepId, request), "Đã thay bước bằng các hành động nhỏ hơn."));
    }
    @PostMapping("/check")
    public ResponseEntity<ApiResponse<StepRefinementResponse>> check(@PathVariable UUID taskId,
            @PathVariable UUID stepId, @Valid @RequestBody ApplyStepRefinementRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(service.check(taskId, stepId, request), "Đã kiểm tra yêu cầu lưu."));
    }
}
