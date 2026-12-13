package com.orbit.exception;

public class EmailUnavailableException extends RuntimeException {
    public EmailUnavailableException() {
        super("Chức năng này chưa khả dụng trong bản demo vì chưa bật gửi email.");
    }
}
