-- 읽은 알림을 지우면 중복 확인 기록(event_id)도 사라지므로, 행은 남기고 읽은 시각만 기록
ALTER TABLE notifications
    ADD COLUMN read_at timestamptz;

-- 목록·개수 조회는 안 읽은 알림만 보므로, 읽은 알림이 쌓여도 느려지지 않게 인덱스에서 제외
DROP INDEX idx_notifications_list;
CREATE INDEX idx_notifications_unread ON notifications (receiver_id, created_at, id) WHERE read_at IS NULL;
