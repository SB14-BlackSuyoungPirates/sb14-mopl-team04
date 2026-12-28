package com.sprint.mopl.user.adapter.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.support.RepositoryTest;
import com.sprint.mopl.user.domain.User;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@RepositoryTest
class UserJpaRepositoryTest {

    @Autowired private UserJpaRepository userJpaRepository;

    @Test
    @DisplayName("사용자 저장 시 UUID와 감사 시각이 자동 생성되고 정규화 이메일로 조회된다")
    void saveAndFindByEmail() {
        User saved =
                userJpaRepository.saveAndFlush(
                        User.create("  Test@Mopl.IO  ", "{bcrypt}encoded", "테스트유저"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();

        Optional<User> found = userJpaRepository.findByEmail("test@mopl.io");
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(saved.getId());
    }
}
