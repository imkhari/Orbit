package com.orbit.dto.request;

import com.orbit.entity.Task;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * DTO nhận danh sách các bước con (Subtasks) đã được người dùng phê duyệt để lưu hàng loạt vào DB.
 */
public record BulkSubtasksRequest(
        @NotNull(message = "Cần gửi danh sách bước nhỏ")
        @Valid
        List<SubtaskItemRequest> subtasks
) {
    public record SubtaskItemRequest(
            UUID id,

            @NotBlank(message = "Tiêu đề bước con không được để trống")
            @Size(max = 255, message = "Tiêu đề không được vượt quá 255 ký tự")
            String title,

            @Min(value = 1, message = "Thời gian ước tính tối thiểu 1 phút")
            @Max(value = 20, message = "Mỗi bước nhỏ tối đa 20 phút. Bạn có thể chia nhỏ thêm.")
            Integer estimatedMinutes,

            Task.EnergyRequirement energyLevel,

            Integer stepOrder,

            Boolean isCompleted
    ) {
        public SubtaskItemRequest {
            if (estimatedMinutes == null) {
                estimatedMinutes = 15;
            }
            if (energyLevel == null) {
                energyLevel = Task.EnergyRequirement.LOW;
            }
            if (isCompleted == null) {
                isCompleted = false;
            }
        }

        public SubtaskItemRequest(
                String title,
                Integer estimatedMinutes,
                Task.EnergyRequirement energyLevel,
                Integer stepOrder,
                Boolean isCompleted
        ) {
            this(null, title, estimatedMinutes, energyLevel, stepOrder, isCompleted);
        }
    }
}
