package com.sprint.mopl.user.application;

import com.sprint.mopl.user.application.provided.UserUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// 다른 도메인이 user 기능을 사용할 때 거치는 파사드. <- 다른 도메인에서 usecase를 가져온다.
@Service
@RequiredArgsConstructor
public class UserApplicationService implements UserUseCase {
    private final UserQueryService userQueryService;
    private final UserCommandService userCommandService;
}
