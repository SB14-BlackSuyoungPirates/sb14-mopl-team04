package com.sprint.mopl.user.adapter.web;

import com.sprint.mopl.user.application.provided.command.UserCommandUseCase;
import com.sprint.mopl.user.application.provided.query.UserQueryUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserApiController {
    private final UserCommandUseCase userCommandUseCase;
    private final UserQueryUseCase userQueryUseCase;
}
