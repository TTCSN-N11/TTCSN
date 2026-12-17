package org.hit.renalinsight.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "app_user")
@Getter
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private String email;
    @Column(name = "password_hash", nullable = false) private String passwordHash;
    @Column(name = "full_name", nullable = false) private String fullName;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20) private Role role;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "user_type", length = 20) private UserType userType;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "requested_user_type", length = 20) private UserType requestedUserType;
    @Column(nullable = false) private boolean enabled = true;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "failed_login_attempts", nullable = false) private int failedLoginAttempts;
    @Column(name = "login_locked_until") private Instant loginLockedUntil;

    protected User() {}
    public User(String email, String passwordHash, String fullName, Role role, Instant createdAt) {
        this.email=email; this.passwordHash=passwordHash; this.fullName=fullName; this.role=role; this.createdAt=createdAt;
        this.userType=role == Role.USER ? UserType.PATIENT : null;
    }
    public void requestDoctor() { requestedUserType=UserType.DOCTOR; enabled=false; }
    public void reviewDoctor(boolean approved) {
        userType=approved ? UserType.DOCTOR : UserType.PATIENT;
        requestedUserType=null; enabled=true;
    }
    public void changeType(UserType type) { userType=type; }
    public void setEnabled(boolean enabled) { this.enabled=enabled; }
    public boolean isLoginLocked(Instant now) { return loginLockedUntil != null && now.isBefore(loginLockedUntil); }
    public void failedLogin(Instant now) {
        if (loginLockedUntil != null && !now.isBefore(loginLockedUntil)) resetLoginFailures();
        failedLoginAttempts++;
        if (failedLoginAttempts >= 5) loginLockedUntil = now.plus(java.time.Duration.ofMinutes(15));
    }
    public void resetLoginFailures() { failedLoginAttempts=0; loginLockedUntil=null; }
}
