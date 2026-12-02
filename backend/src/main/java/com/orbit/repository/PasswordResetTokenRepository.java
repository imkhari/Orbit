package com.orbit.repository;
import com.orbit.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {}
