package com.sprint.mopl.global.config;

import com.sprint.mopl.global.logging.MdcTaskDecorator;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

// @Async 켜기 + 알림 전용 스레드 풀
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig {

    public static final String NOTIFICATION_EXECUTOR = "notificationExecutor";
    public static final String REJECTED_METRIC = "notification.rejected";

    private static final int POOL_SIZE = 4; // DB 커넥션 풀(기본 10개)을 알림이 다 쓰지 않도록 작게 유지
    private static final int QUEUE_CAPACITY = 1000;
    private static final int SHUTDOWN_WAIT_SECONDS = 20;

    // defaultCandidate = false: 이름으로 지정한 곳에서만 쓰이게 해서 스프링 기본 실행기를 대신하지 않도록 함
    @Bean(name = NOTIFICATION_EXECUTOR, defaultCandidate = false)
    public ThreadPoolTaskExecutor notificationExecutor(MeterRegistry meterRegistry) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("notification-");
        executor.setCorePoolSize(POOL_SIZE);
        executor.setMaxPoolSize(POOL_SIZE);
        executor.setQueueCapacity(QUEUE_CAPACITY);
        executor.setTaskDecorator(new MdcTaskDecorator());
        // 알림은 유실될 수 있음: 큐가 가득 차거나 서버가 종료 중이면 저장하지 않고 로그·메트릭만 남김
        // CallerRunsPolicy를 쓰지 않는 이유: 요청 스레드가 원본 DB 커넥션을 쥔 채 알림용 커넥션을 또 기다려 원본 기능까지 막힐 수 있음
        executor.setRejectedExecutionHandler((task, pool) -> {
            String reason = pool.isShutdown() ? "shutdown" : "queue_full";
            meterRegistry.counter(REJECTED_METRIC, "reason", reason).increment();
            log.error(
                    "[NOTIFICATION_REJECTED] 알림을 만들지 못했습니다 (원인={}, 대기={}건)",
                    reason,
                    pool.getQueue().size());
        });
        // 배포로 서버가 내려갈 때 처리 중이던 알림을 마저 저장
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(SHUTDOWN_WAIT_SECONDS);
        return executor;
    }
}
