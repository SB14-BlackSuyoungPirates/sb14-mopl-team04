package com.sprint.mopl.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.required.PasswordHasher;
import com.sprint.mopl.user.domain.User;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserQueryServiceBatchTest {

    @Mock private UserJpaRepository userJpaRepository;
    @Mock private PasswordHasher passwordHasher;
    @InjectMocks private UserQueryService userQueryService;

    @Test
    @DisplayName("빈 목록이나 null 입력 시 DB를 조회하지 않고 빈 Map을 반환한다")
    void getUsersByIds_returnsEmptyWithoutQuery() {
        assertThat(userQueryService.getUsersByIds(null)).isEmpty();
        assertThat(userQueryService.getUsersByIds(List.of())).isEmpty();

        verifyNoInteractions(userJpaRepository);
    }

    @Test
    @DisplayName("중복 ID를 제거해 findAllById를 1회 호출하고 없는 ID는 결과에서 생략한다")
    void getUsersByIds_deduplicatesAndReturnsMap() {
        UUID idA = UUID.randomUUID();
        UUID idB = UUID.randomUUID();
        User userA = User.create("a@mopl.io", "{bcrypt}hash", "유저A");
        ReflectionTestUtils.setField(userA, "id", idA);
        given(userJpaRepository.findAllById(Set.of(idA, idB))).willReturn(List.of(userA));

        Map<UUID, User> result = userQueryService.getUsersByIds(List.of(idA, idA, idB));

        assertThat(result).containsOnlyKeys(idA);
        assertThat(result.get(idA)).isSameAs(userA);
        verify(userJpaRepository).findAllById(Set.of(idA, idB));
    }

    @Test
    @DisplayName("existsById는 리포지토리 존재 여부를 그대로 반환한다")
    void existsById_delegatesToRepository() {
        UUID id = UUID.randomUUID();
        given(userJpaRepository.existsById(id)).willReturn(true);

        assertThat(userQueryService.existsById(id)).isTrue();
    }
}
