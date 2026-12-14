package com.orbit.controller;

import com.orbit.dto.response.ApiResponse;
import com.orbit.security.CurrentAccount;
import com.orbit.service.GoogleCalendarService;
import com.orbit.service.GoogleOAuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/google")
@RequiredArgsConstructor
public class GoogleController {
    private final GoogleOAuthService oauth;
    private final GoogleCalendarService calendar;

    public record Ticket(@jakarta.validation.constraints.NotNull @Pattern(regexp = "[A-Za-z0-9_-]{43}") String ticket) {}

    @PostMapping("/sign-in/start")
    public ApiResponse<GoogleOAuthService.Start> signIn() {
        return ApiResponse.ok(oauth.start(GoogleOAuthService.Purpose.SIGN_IN, null), null);
    }

    @PostMapping("/sign-in/finish")
    public ResponseEntity<ApiResponse<GoogleOAuthService.Result>> finishSignIn(@Valid @RequestBody Ticket request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.ok(oauth.finish(request.ticket(), null), null));
    }

    @PostMapping("/link/start")
    public ApiResponse<GoogleOAuthService.Start> link() {
        return ApiResponse.ok(oauth.start(GoogleOAuthService.Purpose.LINK, CurrentAccount.require().getId()), null);
    }

    @PostMapping("/calendar/start")
    public ApiResponse<GoogleOAuthService.Start> connect() {
        return ApiResponse.ok(oauth.start(GoogleOAuthService.Purpose.CALENDAR, CurrentAccount.require().getId()), null);
    }

    @PostMapping("/account/finish")
    public ApiResponse<GoogleOAuthService.Result> finishAccount(@Valid @RequestBody Ticket request) {
        return ApiResponse.ok(oauth.finish(request.ticket(), CurrentAccount.require().getId()), null);
    }

    @GetMapping(value = "/callback", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> callback(@RequestParam(required = false) String state, @RequestParam(required = false) String code) {
        oauth.callback(state, code);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("Referrer-Policy", "no-referrer")
            .header("Content-Security-Policy", "default-src 'none'")
            .body("""
                <!doctype html><html lang="vi"><meta charset="utf-8"><meta name="viewport" content="width=device-width">
                <title>Orbit</title><main><h1>Quay lại Orbit</h1><p>Mở lại ứng dụng để xem kết quả kết nối Google.</p>
                <p><a href="orbitadhd://google-return">Mở Orbit / Open Orbit</a></p>
                <h2>Return to Orbit</h2><p>If the app does not open, return to it manually to see the result.</p></main></html>
                """);
    }

    @GetMapping("/calendar")
    public ApiResponse<GoogleCalendarService.Status> calendar() {
        return ApiResponse.ok(calendar.status(CurrentAccount.require().getId()), null);
    }

    @PostMapping("/calendar/sync")
    public ApiResponse<GoogleCalendarService.Status> sync() {
        return ApiResponse.ok(calendar.sync(CurrentAccount.require().getId()), null);
    }

    @DeleteMapping("/calendar")
    public ApiResponse<GoogleCalendarService.Status> disconnect() {
        var owner = CurrentAccount.require().getId();
        calendar.disconnect(owner);
        return ApiResponse.ok(calendar.status(owner), null);
    }
}
