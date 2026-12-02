package com.orbit.controller;

import com.orbit.security.CurrentAccount;
import com.orbit.dto.request.LoginRequest;
import com.orbit.dto.request.RefreshTokenRequest;
import com.orbit.dto.request.RegisterRequest;
import com.orbit.dto.request.UpdateEnergyRequest;
import com.orbit.dto.response.ApiResponse;
import com.orbit.dto.response.AuthResponse;
import com.orbit.dto.response.UserResponse;
import com.orbit.entity.User;
import com.orbit.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final com.orbit.service.AuthSessionService sessions;
    private final com.orbit.service.AccountLifecycleService accounts;

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@RequestHeader("Authorization") String authorization) {
        sessions.logout(authorization.substring(7), CurrentAccount.require().getId());
        return ResponseEntity.ok(ApiResponse.ok(null, "Đã đăng xuất."));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgot(@Valid @RequestBody com.orbit.dto.request.ForgotPasswordRequest request) {
        accounts.forgot(request.email());
        return ResponseEntity.ok(ApiResponse.ok(null, "Nếu tài khoản hỗ trợ mật khẩu, hướng dẫn sẽ được gửi qua email."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> reset(@Valid @RequestBody com.orbit.dto.request.ResetPasswordRequest request) {
        accounts.reset(request);
        return ResponseEntity.ok(ApiResponse.ok(null, "Đã đặt lại mật khẩu. Bạn có thể đăng nhập lại."));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> change(@Valid @RequestBody com.orbit.dto.request.ChangePasswordRequest request) {
        accounts.change(CurrentAccount.require().getId(), request);
        return ResponseEntity.ok(ApiResponse.ok(null, "Đã đổi mật khẩu. Bạn có thể đăng nhập lại."));
    }

    @PostMapping("/me/delete-code")
    public ResponseEntity<ApiResponse<Void>> deletionCode() {
        accounts.requestDeletion(CurrentAccount.require().getId());
        return ResponseEntity.ok(ApiResponse.ok(null, "Hướng dẫn xác nhận sẽ được gửi qua email."));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> delete(@Valid @RequestBody com.orbit.dto.request.DeleteAccountRequest request) {
        accounts.delete(CurrentAccount.require().getId(), request.code());
        return ResponseEntity.ok(ApiResponse.ok(null, "Đã xóa tài khoản và dữ liệu Orbit."));
    }


    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        log.info("REST request to register account");
        UserResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.ok(response, "Đăng ký thành công. Bạn có thể đăng nhập bằng tài khoản vừa tạo."));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        log.info("REST request to sign in");
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.ok(response, "Đăng nhập thành công! Chào mừng bạn trở lại Orbit 🌌"));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        AuthResponse response = authService.refreshToken(request);
        return ResponseEntity.ok(ApiResponse.ok(response, "Làm mới phiên làm việc thành công"));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser() {
        User currentUser = CurrentAccount.require();
        UserResponse response = authService.getCurrentUser(currentUser.getId());
        return ResponseEntity.ok(ApiResponse.ok(response, "Lấy thông tin người dùng thành công"));
    }

    @PatchMapping("/me/energy")
    public ResponseEntity<ApiResponse<UserResponse>> updateEnergyLevel(
        @Valid @RequestBody UpdateEnergyRequest request
    ) {
        User currentUser = CurrentAccount.require();
        UserResponse response = authService.updateEnergyLevel(currentUser.getId(), request.energyLevel());
        return ResponseEntity.ok(ApiResponse.ok(response, "Đã cập nhật mức năng lượng hiện tại"));
    }

    @PutMapping("/me/profile")
    public ResponseEntity<ApiResponse<UserResponse>> updateProfile(
        @Valid @RequestBody com.orbit.dto.request.UpdateProfileRequest request
    ) {
        User currentUser = CurrentAccount.require();
        UserResponse response = authService.updateProfile(currentUser.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok(response, "Cập nhật hồ sơ cá nhân thành công! 🌿"));
    }
}
