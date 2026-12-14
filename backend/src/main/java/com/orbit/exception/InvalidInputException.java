package com.orbit.exception;

/**
 * Ngoại lệ cho các lỗi kiểm tra dữ liệu đầu vào thuộc phạm vi nghiệp vụ (HTTP 400).
 */
public class InvalidInputException extends RuntimeException {

    public InvalidInputException(String message) {
        super(message);
    }
}
