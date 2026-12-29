package com.sprint.mopl.global.logging;

import java.util.Map;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

// MDC는 스레드마다 따로라서 비동기 스레드로 넘어가면 requestId·userId가 사라짐
// 작업을 맡긴 스레드의 MDC를 복사해 두었다가 실행 스레드에 옮겨 요청 로그와 비동기 로그를 이어 줌
public class MdcTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable runnable) {
        Map<String, String> callerContext = MDC.getCopyOfContextMap();
        return () -> {
            Map<String, String> previousContext = MDC.getCopyOfContextMap();
            restore(callerContext);
            try {
                runnable.run();
            } finally {
                // 스레드가 재사용되므로 원래 상태로 되돌려 다음 작업에 값이 섞이지 않게 함
                restore(previousContext);
            }
        };
    }

    private static void restore(Map<String, String> context) {
        if (context == null) {
            MDC.clear();
            return;
        }
        MDC.setContextMap(context);
    }
}
