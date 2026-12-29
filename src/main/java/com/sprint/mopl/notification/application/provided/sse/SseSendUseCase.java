package com.sprint.mopl.notification.application.provided.sse;

import java.util.UUID;

// SSE 공통 전송 Port — 알림과 비활성 DM([DM05])이 함께 사용
public interface SseSendUseCase {

    // 수신자가 연결 중이 아니면 아무 일도 하지 않고, 전송에 실패해도 예외를 던지지 않음
    // 롤백된 데이터가 화면에 보이지 않도록 트랜잭션이 커밋된 뒤에 호출할 것
    // eventId: 이벤트 고유 ID (알림 ID, DM 메시지 ID)
    void send(UUID receiverId, SseEventType type, UUID eventId, Object data);
}
