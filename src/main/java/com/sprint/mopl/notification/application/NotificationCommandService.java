package com.sprint.mopl.notification.application;

import com.sprint.mopl.global.exception.MoplException;
import com.sprint.mopl.notification.adapter.persistence.NotificationJpaRepository;
import com.sprint.mopl.notification.adapter.persistence.NotificationReceiverJpaRepository;
import com.sprint.mopl.notification.adapter.web.dto.response.NotificationDto;
import com.sprint.mopl.notification.application.provided.command.NotificationCommandUseCase;
import com.sprint.mopl.notification.application.provided.sse.SseEventType;
import com.sprint.mopl.notification.application.provided.sse.SseSendUseCase;
import com.sprint.mopl.notification.domain.Notification;
import com.sprint.mopl.notification.domain.NotificationMessage;
import com.sprint.mopl.notification.domain.exception.NotificationErrorType;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 클래스에 @Transactional을 붙이지 않음 — 수만 명 분을 한 트랜잭션으로 묶으면 커넥션을 오래 잡고, 한 번 실패에 전부 롤백됨
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationCommandService implements NotificationCommandUseCase {

    static final int PAGE_SIZE = 500;

    private static final String UNIQUE_VIOLATION_SQL_STATE = "23505"; // PostgreSQL 유니크 제약 위반
    private static final UUID FIRST_CURSOR = new UUID(0L, 0L); // 가장 작은 UUID부터 시작

    private final NotificationReceiverJpaRepository receiverJpaRepository;
    private final NotificationWriter notificationWriter;
    private final NotificationJpaRepository notificationJpaRepository;
    private final SseSendUseCase sseSendUseCase;

    @Override
    public void notifyUser(UUID receiverId, NotificationMessage message) {
        int saved = save(List.of(receiverId), message);
        log.debug("[NOTIFICATION] 알림 저장: eventId={}, 저장={}건", message.eventId(), saved);
    }

    @Override
    public void notifyUser(UUID receiverId, UUID actorId, NotificationMessage message) {
        if (receiverId.equals(actorId)) {
            return;
        }
        notifyUser(receiverId, message);
    }

    @Override
    public void notifyFollowers(UUID actorId, NotificationMessage message) {
        Pageable page = PageRequest.ofSize(PAGE_SIZE);
        notifyAll(
                lastId -> receiverJpaRepository.findFollowerIds(actorId, lastId, page),
                actorId,
                message);
    }

    @Override
    public void notifySubscribers(UUID playlistId, UUID actorId, NotificationMessage message) {
        Pageable page = PageRequest.ofSize(PAGE_SIZE);
        notifyAll(
                lastId -> receiverJpaRepository.findSubscriberIds(playlistId, lastId, page),
                actorId,
                message);
    }

    @Override
    @Transactional
    public void read(UUID userId, UUID notificationId) {
        Map<String, String> details = Map.of("notificationId", notificationId.toString());
        Notification notification =
                notificationJpaRepository
                        .findByIdAndReadAtIsNull(notificationId)
                        .orElseThrow(() ->
                                new MoplException(
                                        NotificationErrorType.NOTIFICATION_NOT_FOUND, details));
        if (!notification.isReceivedBy(userId)) {
            throw new MoplException(NotificationErrorType.NOTIFICATION_FORBIDDEN, details);
        }
        notification.markAsRead();
    }

    private void notifyAll(
            Function<UUID, List<UUID>> pageReader, UUID actorId, NotificationMessage message) {
        UUID lastId = FIRST_CURSOR;
        int saved = 0;
        int failed = 0;
        List<UUID> receiverIds;
        do {
            receiverIds = pageReader.apply(lastId);
            if (receiverIds.isEmpty()) {
                break;
            }
            lastId = receiverIds.getLast();
            List<UUID> targets = receiverIds.stream().filter(id -> !id.equals(actorId)).toList();
            SaveResult result = savePage(targets, message);
            saved += result.saved();
            failed += result.failed();
        } while (receiverIds.size() == PAGE_SIZE);
        log.info(
                "[NOTIFICATION] 대량 알림 저장: eventId={}, 저장={}건, 실패={}명",
                message.eventId(),
                saved,
                failed);
    }

    // 한 묶음이 실패해도 나머지 수신자는 알림을 받아야 하므로 예외를 밖으로 던지지 않음
    private SaveResult savePage(List<UUID> receiverIds, NotificationMessage message) {
        try {
            return new SaveResult(save(receiverIds, message), 0);
        } catch (DataIntegrityViolationException e) {
            // 수신자 한 명의 문제(예: 그 사이 삭제된 사용자)로 묶음 전체가 롤백된 것이므로 한 명씩 다시 저장
            log.warn(
                    "[NOTIFICATION] 묶음 저장 실패, 한 명씩 다시 저장: eventId={}, 원인={}",
                    message.eventId(),
                    e.getMessage());
            return saveOneByOne(receiverIds, message);
        } catch (RuntimeException e) {
            // DB 연결 실패 같은 오류는 한 명씩 해도 똑같이 실패하므로 나누지 않음
            log.error("[NOTIFICATION] 묶음 저장 실패: eventId={}", message.eventId(), e);
            return new SaveResult(0, receiverIds.size());
        }
    }

    private SaveResult saveOneByOne(List<UUID> receiverIds, NotificationMessage message) {
        int saved = 0;
        int failed = 0;
        for (UUID receiverId : receiverIds) {
            try {
                saved += save(List.of(receiverId), message);
            } catch (RuntimeException e) {
                failed++;
                log.error(
                        "[NOTIFICATION] 알림 저장 실패: eventId={}, receiverId={}",
                        message.eventId(),
                        receiverId,
                        e);
            }
        }
        return new SaveResult(saved, failed);
    }

    // saveNew의 트랜잭션이 커밋된 뒤에 보내므로, 롤백된 알림이 화면에 뜨지 않음
    private int save(List<UUID> receiverIds, NotificationMessage message) {
        List<Notification> saved = saveWithRetry(receiverIds, message);
        for (Notification notification : saved) {
            NotificationDto dto = NotificationDto.from(notification);
            sseSendUseCase.send(dto.receiverId(), SseEventType.NOTIFICATIONS, dto.id(), dto);
        }
        return saved.size();
    }

    // 중복 확인과 저장 사이에 다른 서버가 같은 알림을 먼저 저장하면 유니크 제약에 걸림
    // 그때는 상대 트랜잭션이 이미 커밋된 뒤라, 한 번만 다시 하면 중복을 빼고 저장됨
    private List<Notification> saveWithRetry(List<UUID> receiverIds, NotificationMessage message) {
        try {
            return notificationWriter.saveNew(receiverIds, message);
        } catch (DataIntegrityViolationException e) {
            if (!isUniqueViolation(e)) {
                throw e; // 외래 키 위반 등은 다시 해도 같은 이유로 실패함
            }
            return notificationWriter.saveNew(receiverIds, message);
        }
    }

    private static boolean isUniqueViolation(Throwable e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql
                    && UNIQUE_VIOLATION_SQL_STATE.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    private record SaveResult(int saved, int failed) {}
}
