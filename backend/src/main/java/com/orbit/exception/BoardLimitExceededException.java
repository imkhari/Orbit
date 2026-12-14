package com.orbit.exception;

/**
 * Ngoại lệ được kích hoạt khi người dùng vượt quá giới hạn tối đa 5 bảng hoạt động (Edge Case 07).
 */
public class BoardLimitExceededException extends RuntimeException {

    private static final String DEFAULT_MESSAGE =
        "Không gian gọn gàng giúp tâm trí nhẹ nhõm! Bạn đang có 5 bảng hoạt động. Hãy lưu trữ bớt 1 bảng cũ để tạo bảng mới nhé. 🌿";

    public BoardLimitExceededException() {
        super(DEFAULT_MESSAGE);
    }

    public BoardLimitExceededException(String message) {
        super(message);
    }
}
