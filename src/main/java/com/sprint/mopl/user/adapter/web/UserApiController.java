package com.sprint.mopl.user.adapter.web;

import com.sprint.mopl.user.adapter.web.dto.request.UserCreateRequest;
import com.sprint.mopl.user.adapter.web.dto.response.UserDto;
import com.sprint.mopl.user.application.provided.command.CreateUserCommand;
import com.sprint.mopl.user.application.provided.command.UserCommandUseCase;
import com.sprint.mopl.user.application.provided.query.UserQueryUseCase;
import com.sprint.mopl.user.domain.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "사용자 관리")
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserApiController {

    private final UserCommandUseCase userCommandUseCase;
    private final UserQueryUseCase userQueryUseCase;

    @PostMapping
    @Operation(summary = "사용자 등록(회원가입)")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (검증 실패·이메일/이름 중복)")
    })
    public ResponseEntity<UserDto> signUp(@Valid @RequestBody UserCreateRequest request) {
        CreateUserCommand command =
                new CreateUserCommand(request.name(), request.email(), request.password());
        User created = userCommandUseCase.create(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(UserDto.from(created));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "사용자 상세 조회")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "성공"),
        @ApiResponse(responseCode = "404", description = "사용자 없음")
    })
    public ResponseEntity<UserDto> getUser(@PathVariable UUID userId) {
        User user = userQueryUseCase.getUser(userId);
        return ResponseEntity.ok(UserDto.from(user));
    }
}
