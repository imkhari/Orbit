package com.orbit.exception;

import com.orbit.dto.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingEndpoint() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error("Đường dẫn này chưa có trong Orbit API."));
    }

    @ExceptionHandler(EmailUnavailableException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleEmailUnavailable(EmailUnavailableException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ApiResponse<>(false,
            Map.of("code", "EMAIL_DELIVERY_UNAVAILABLE"), ex.getMessage(), java.time.Instant.now()));
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ApiResponse<Void>> handleRateLimit(TooManyRequestsException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .body(ApiResponse.error("Bạn đã thử nhiều lần. Hãy nghỉ một chút rồi thử lại."));
    }

    @ExceptionHandler(TaskMutationConflictException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleMutationConflict(TaskMutationConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiResponse<>(false,
            Map.of("code", ex.getCode(), "task", ex.getTask()),
            "Việc đã thay đổi trên máy chủ. Bạn có thể xem lại trước khi đồng bộ.", java.time.Instant.now()));
    }

    @ExceptionHandler(TaskCaptureGoneException.class)
    public ResponseEntity<ApiResponse<Void>> handleCaptureGone(TaskCaptureGoneException ex) {
        return ResponseEntity.status(HttpStatus.GONE).body(ApiResponse.error("Việc này đã được xóa."));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthentication(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error(ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error("Thông tin gửi lên chưa hợp lệ."));
    }

    @ExceptionHandler(InvalidInputException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidInput(InvalidInputException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ex.getMessage()));
    }

    @ExceptionHandler(RegistrationException.class)
    public ResponseEntity<ApiResponse<Void>> handleRegistration(RegistrationException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ex.getMessage()));
    }

    @ExceptionHandler(BoardLimitExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleBoardLimitExceeded(BoardLimitExceededException ex) {
        log.warn("Board active limit violation intercepted: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * Bắt lỗi vi phạm giới hạn đơn nhiệm (WIP Limit = 1 ở cột DOING).
     * Trả về HTTP 409 Conflict với thông điệp nhẹ nhàng, trấn an và hỗ trợ nhận thức.
     */
    @ExceptionHandler(WipLimitExceededException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleWipLimitExceeded(WipLimitExceededException ex) {
        log.warn("WIP Limit violation intercepted: {}", ex.getMessage());

        Map<String, Object> errorDetails = Map.of(
            "rule", "SINGLE_TASK_WIP_LIMIT",
            "limit", 1,
            "column", "DOING",
            "actionRequired", "Hoàn thành hoặc chuyển task hiện tại về Todo"
        );

        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ApiResponse<>(
                false,
                errorDetails,
                ex.getMessage(),
                java.time.Instant.now()
            ));
    }

    /**
     * Bắt lỗi vi phạm toàn vẹn dữ liệu Database.
     * Chỉ ánh xạ sang WIP Limit khi đúng là vi phạm ràng buộc idx_user_single_active_doing;
     * các xung đột dữ liệu khác trả về thông điệp xung đột chung an toàn, không lộ SQL.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        if (isWipConstraintViolation(ex)) {
            log.warn("Concurrent WIP Limit violation intercepted on database constraint");
            return handleWipLimitExceeded(new WipLimitExceededException());
        }

        log.warn("Database data integrity conflict intercepted");
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error("Dữ liệu đang có xung đột hoặc không thể cập nhật lúc này. Bạn vui lòng tải lại và thử lại nhé."));
    }

    private boolean isWipConstraintViolation(Throwable ex) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof ConstraintViolationException cve) {
                String constraintName = cve.getConstraintName();
                if (constraintName != null
                    && constraintName.toLowerCase(Locale.ROOT).contains("idx_user_single_active_doing")) {
                    return true;
                }
            }
            String message = cause.getMessage();
            if (message != null) {
                String lower = message.toLowerCase(Locale.ROOT);
                if (lower.contains("idx_user_single_active_doing")
                    || lower.contains("unique constraint failed: tasks.user_id")) {
                    return true;
                }
            }
            cause = cause.getCause();
        }
        return false;
    }

    /**
     * Bắt lỗi dữ liệu đầu vào không hợp lệ (@Valid DTO validation).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidationExceptions(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String fieldName = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });

        log.warn("Validation failed for request: {}", errors);

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ApiResponse<>(
                false,
                errors,
                "Dữ liệu đầu vào không hợp lệ. Vui lòng kiểm tra lại các trường thông tin.",
                java.time.Instant.now()
            ));
    }

    /**
     * Bắt lỗi không tìm thấy tài nguyên (HTTP 404).
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleResourceNotFound(ResourceNotFoundException ex) {
        log.warn("Resource not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * Bắt lỗi JSON không đọc được (Enum không hợp lệ, cú pháp sai).
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleMalformedJson(HttpMessageNotReadableException ex) {
        log.warn("Malformed JSON or invalid enum value: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.error("Định dạng dữ liệu gửi lên không hợp lệ hoặc giá trị Enum không đúng chuẩn."));
    }

    /**
     * Bắt lỗi hệ thống chung — bảo vệ an toàn thông tin, không làm lộ stacktrace.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneralException(Exception ex) {
        log.error("Unhandled internal server error: ", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.error("Hệ thống Orbit đang tạm thời xử lý, bạn vui lòng thử lại sau giây lát nhé."));
    }
}
