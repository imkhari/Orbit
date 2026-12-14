package com.orbit.service;

import com.orbit.dto.request.*;
import com.orbit.entity.*;
import com.orbit.repository.*;
import com.orbit.exception.InvalidInputException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

@Service @RequiredArgsConstructor @Slf4j
@Transactional(readOnly = true)
public class AccountLifecycleService {
    private final UserRepository users;
    private final PasswordResetTokenRepository resets;
    private final AuthSessionService sessions;
    private final PasswordResetCodeSender mail;
    private final PasswordEncoder passwords;
    private final EntityManager entities;
    private final TaskCaptureRepository captures;
    private final CalendarConnectionRepository calendars;
    private final TransactionTemplate transactions;

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public void forgot(String email) {
        mail.requireAvailable();
        UUID owner = transactions.execute(status -> users.findByEmail(email.strip().toLowerCase(Locale.ROOT))
            .filter(User::isPasswordEnabled).map(User::getId).orElse(null));
        if (owner != null) sendCode(owner, "RESET_PASSWORD");
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public void requestDeletion(UUID owner) { mail.requireAvailable(); sendCode(owner, "DELETE_ACCOUNT"); }

    // Commit a single reservation before sending email, so provider errors cannot bypass cooldown.
    private void sendCode(UUID owner, String purpose) {
        String raw = AuthSessionService.randomToken();
        String email = transactions.execute(status -> {
            var user = users.lockById(owner).orElseThrow(AccountLifecycleService::invalid);
            var previous = resets.findById(owner).orElse(null);
            Instant now = Instant.now();
            if (previous != null && previous.getSentAt().plusSeconds(60).isAfter(now)) return null;
            var token = new PasswordResetToken();
            token.setUserId(owner); token.setTokenHash(AuthSessionService.hash(raw)); token.setPurpose(purpose);
            token.setSentAt(now); token.setExpiresAt(now.plusSeconds(600));
            resets.save(token);
            return user.getEmail();
        });
        if (email == null) return;
        try { mail.send(email, raw, purpose); }
        catch (RuntimeException failure) { log.warn("Account verification email could not be delivered"); }
    }

    @Transactional(noRollbackFor = InvalidInputException.class)
    public void reset(ResetPasswordRequest request) {
        mail.requireAvailable();
        var id = users.findByEmail(request.email().strip().toLowerCase(Locale.ROOT))
            .map(User::getId).orElseThrow(AccountLifecycleService::invalid);
        var user = users.lockById(id).orElseThrow(AccountLifecycleService::invalid);
        if (!user.isPasswordEnabled()) throw invalid();
        verify(id, request.code(), "RESET_PASSWORD");
        validatePassword(request.password());
        user.setPasswordHash(passwords.encode(request.password()));
        user.setUpdatedAt(Instant.now());
        sessions.revokeAll(id);
        resets.deleteById(id);
    }

    @Transactional
    public void change(UUID owner, ChangePasswordRequest request) {
        var user = users.lockById(owner).orElseThrow(AccountLifecycleService::invalid);
        if (!user.isPasswordEnabled() || !passwords.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidInputException("Mật khẩu hiện tại chưa chính xác hoặc tài khoản dùng Google.");
        }
        validatePassword(request.password());
        user.setPasswordHash(passwords.encode(request.password())); user.setUpdatedAt(Instant.now());
        sessions.revokeAll(owner);
        resets.deleteById(owner);
    }

    // Email verification also allows Google-only owners to reauthenticate without creating a password.
    @Transactional(noRollbackFor = InvalidInputException.class)
    public void delete(UUID owner, String code) {
        mail.requireAvailable();
        users.lockById(owner).orElseThrow(AccountLifecycleService::invalid);
        verify(owner, code, "DELETE_ACCOUNT");
        sessions.revokeAll(owner);
        resets.deleteById(owner);
        entities.createQuery("delete from FocusSession f where f.user.id = :owner").setParameter("owner", owner).executeUpdate();
        entities.createQuery("delete from Subtask s where s.task.user.id = :owner").setParameter("owner", owner).executeUpdate();
        captures.deleteByOwner(owner);
        entities.createQuery("delete from Task t where t.user.id = :owner").setParameter("owner", owner).executeUpdate();
        entities.createQuery("delete from Board b where b.user.id = :owner").setParameter("owner", owner).executeUpdate();
        entities.createQuery("delete from StreakHistory s where s.user.id = :owner").setParameter("owner", owner).executeUpdate();
        calendars.deleteById(owner);
        users.deleteById(owner);
        // Remote Google events are left untouched. Stored authorization is removed with the connection.
    }

    private void verify(UUID owner, String code, String purpose) {
        var token = resets.findById(owner).orElseThrow(AccountLifecycleService::invalid);
        if (token.getAttempts() >= 5 || !token.getExpiresAt().isAfter(Instant.now()) || !purpose.equals(token.getPurpose())) throw invalid();
        token.setAttempts(token.getAttempts() + 1);
        if (!MessageDigest.isEqual(token.getTokenHash().getBytes(StandardCharsets.US_ASCII),
            AuthSessionService.hash(code).getBytes(StandardCharsets.US_ASCII))) throw invalid();
    }

    private static void validatePassword(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidInputException("Mật khẩu quá dài. Hãy dùng tối đa 72 byte UTF-8.");
        }
    }

    private static InvalidInputException invalid() {
        return new InvalidInputException("Mã xác nhận chưa hợp lệ hoặc đã hết hạn. Bạn có thể yêu cầu mã mới.");
    }
}
