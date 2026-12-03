package uz.tradehub.tradehubstarter.user;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(unique = true, nullable = false, length = 100)
    private String username;
    @Column(nullable = false)
    private String password;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;
    @Column(nullable = false)
    private Boolean enabled;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public User( String username, String password, Role role) {
        if (username == null || username.isBlank() || username.length()>100)
            throw new IllegalArgumentException("Username is null or empty");
        if (password == null || password.isBlank())
            throw new IllegalArgumentException("Password is null or empty");
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
        this.username = username;
        this.password = password;
        this.role = role;
        this.enabled = true;
    }
}
