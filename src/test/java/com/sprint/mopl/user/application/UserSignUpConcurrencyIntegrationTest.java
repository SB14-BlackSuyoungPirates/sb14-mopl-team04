package com.sprint.mopl.user.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.support.DatabaseCleaner;
import com.sprint.mopl.support.IntegrationTest;
import com.sprint.mopl.user.adapter.persistence.UserJpaRepository;
import com.sprint.mopl.user.application.provided.command.CreateUserCommand;
import com.sprint.mopl.user.application.provided.command.UserCommandUseCase;
import com.sprint.mopl.user.domain.exception.UserErrorType;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class UserSignUpConcurrencyIntegrationTest {

    @Autowired private UserCommandUseCase userCommandUseCase;
    @Autowired private UserJpaRepository userJpaRepository;
    @Autowired private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
    }

    @AfterEach
    void tearDown() {
        databaseCleaner.clean();
    }

    @Test
    @DisplayName("동일 이메일로 2스레드가 동시에 가입하면 1명만 성공하고 1명은 EMAIL_ALREADY_EXISTS, DB에는 1행만 남는다")
    void concurrentDuplicateEmailSignUp() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        try {
            Future<String> f1 = pool.submit(() -> runSignUp(ready, start, "유저1"));
            Future<String> f2 = pool.submit(() -> runSignUp(ready, start, "유저2"));

            ready.await();
            start.countDown();

            assertThat(List.of(f1.get(), f2.get()))
                    .containsExactlyInAnyOrder("OK", UserErrorType.EMAIL_ALREADY_EXISTS.name());
            assertThat(userJpaRepository.count()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    private String runSignUp(CountDownLatch ready, CountDownLatch start, String name)
            throws InterruptedException {
        ready.countDown();
        start.await();
        try {
            userCommandUseCase.create(new CreateUserCommand(name, "race@mopl.io", "Password1!"));
            return "OK";
        } catch (MoplException e) {
            return e.getErrorType().name();
        }
    }
}
