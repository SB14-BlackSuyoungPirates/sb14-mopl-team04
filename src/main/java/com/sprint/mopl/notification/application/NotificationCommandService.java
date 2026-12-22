package com.sprint.mopl.notification.application;

import com.sprint.mopl.notification.adapter.persistence.NotificationReceiverJpaRepository;
import com.sprint.mopl.notification.application.provided.command.NotificationCommandUseCase;
import com.sprint.mopl.notification.domain.NotificationMessage;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

// 여기에 @Transactional을 붙이지 않음 — 수만 명 분을 한 트랜잭션으로 묶으면 커넥션을 오래 잡고, 한 번 실패에 전부 롤백됨
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationCommandService implements NotificationCommandUseCase {

    static final int PAGE_SIZE = 500;

    private static final UUID FIRST_CURSOR = new UUID(0L, 0L); // 가장 작은 UUID부터 시작

    private final NotificationReceiverJpaRepository receiverJpaRepository;
    private final NotificationWriter notificationWriter;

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

    private void notifyAll(
            Function<UUID, List<UUID>> pageReader, UUID actorId, NotificationMessage message) {
        UUID lastId = FIRST_CURSOR;
        int saved = 0;
        int failedPages = 0;
        List<UUID> receiverIds;
        do {
            receiverIds = pageReader.apply(lastId);
            if (receiverIds.isEmpty()) {
                break;
            }
            lastId = receiverIds.getLast();
            List<UUID> targets = receiverIds.stream().filter(id -> !id.equals(actorId)).toList();
            try {
                saved += save(targets, message);
            } catch (RuntimeException e) {
                // 한 묶음이 실패해도 나머지 수신자는 알림을 받아야 하므로 계속 진행
                failedPages++;
                log.error("[NOTIFICATION] 묶음 저장 실패: eventId={}", message.eventId(), e);
            }
        } while (receiverIds.size() == PAGE_SIZE);
        log.info(
                "[NOTIFICATION] 대량 알림 저장: eventId={}, 저장={}건, 실패={}묶음",
                message.eventId(),
                saved,
                failedPages);
    }

    // 중복 확인과 저장 사이에 다른 서버가 같은 알림을 먼저 저장하면 유니크 제약에 걸림
    // 그때는 상대 트랜잭션이 이미 커밋된 뒤라, 한 번만 다시 하면 중복을 빼고 저장됨
    private int save(List<UUID> receiverIds, NotificationMessage message) {
        try {
            return notificationWriter.saveNew(receiverIds, message);
        } catch (DataIntegrityViolationException e) {
            return notificationWriter.saveNew(receiverIds, message);
        }
    }
}
