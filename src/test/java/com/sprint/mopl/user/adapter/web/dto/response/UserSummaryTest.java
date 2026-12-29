package com.sprint.mopl.user.adapter.web.dto.response;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.user.domain.User;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class UserSummaryTest {

    @Test
    @DisplayName("UserSummary.from은 id·name·profileImageUrl만 매핑한다")
    void from_mapsThreeFields() {
        UUID id = UUID.randomUUID();
        User user = User.createSocial("u@mopl.io", "닉네임", "https://img.mopl.io/a.png");
        ReflectionTestUtils.setField(user, "id", id);

        UserSummary summary = UserSummary.from(user);

        assertThat(summary.userId()).isEqualTo(id);
        assertThat(summary.name()).isEqualTo("닉네임");
        assertThat(summary.profileImageUrl()).isEqualTo("https://img.mopl.io/a.png");
    }
}
