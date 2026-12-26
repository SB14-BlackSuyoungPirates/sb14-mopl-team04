package com.sprint.mopl.user.domain;

import com.sprint.mopl.global.entity.BaseUpdatableEntity;
import com.sprint.mopl.global.type.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Locale;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseUpdatableEntity {

    @Column(nullable = false, unique = true)
    private String email;

    private String password;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @Column(columnDefinition = "text")
    private String profileImageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.USER;

    @Column(nullable = false)
    private boolean locked = false;

    private User(String email, String password, String name, String profileImageUrl, Role role) {
        this.email = email;
        this.password = password;
        this.name = name;
        this.profileImageUrl = profileImageUrl;
        this.role = role;
        this.locked = false;
    }

    public static String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public static User create(String email, String encodedPassword, String name) {
        return new User(normalizeEmail(email), encodedPassword, name.strip(), null, Role.USER);
    }

    public static User createAdmin(String email, String encodedPassword, String name) {
        return new User(normalizeEmail(email), encodedPassword, name.strip(), null, Role.ADMIN);
    }

    public static User createSocial(String email, String name, String profileImageUrl) {
        return new User(normalizeEmail(email), null, name.strip(), profileImageUrl, Role.USER);
    }
}
