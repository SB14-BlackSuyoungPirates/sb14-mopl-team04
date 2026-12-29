package com.sprint.mopl.global.logging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class MdcTaskDecoratorTest {

    private final MdcTaskDecorator decorator = new MdcTaskDecorator();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
        MDC.clear();
    }

    @Test
    @DisplayName("비동기 스레드에서도 요청 스레드의 requestId가 유지된다")
    void keepsRequestId() throws Exception {
        MDC.put(MdcKey.REQUEST_ID, "req-1");

        assertThat(runAndGetRequestId()).isEqualTo("req-1");
    }

    @Test
    @DisplayName("재사용된 스레드에 이전 작업의 requestId가 남지 않는다")
    void doesNotLeakToNextTask() throws Exception {
        MDC.put(MdcKey.REQUEST_ID, "req-1");
        runAndGetRequestId();
        MDC.clear();

        assertThat(runAndGetRequestId()).isNull();
    }

    private String runAndGetRequestId() throws Exception {
        AtomicReference<String> requestId = new AtomicReference<>();
        executor.submit(decorator.decorate(() -> requestId.set(MDC.get(MdcKey.REQUEST_ID)))).get();
        return requestId.get();
    }
}
