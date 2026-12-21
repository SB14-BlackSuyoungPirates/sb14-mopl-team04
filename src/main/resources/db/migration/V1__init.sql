-- 공용·운영 DB 적용 이후에는 수정하지 말고 새 번호의 파일을 추가해야 됨.

CREATE TABLE users
(
    id                uuid PRIMARY KEY,
    email             varchar(255) NOT NULL UNIQUE,
    password          varchar(255),
    name              varchar(50)  NOT NULL UNIQUE,
    profile_image_url text,
    role              varchar(20)  NOT NULL DEFAULT 'USER',
    locked            boolean      NOT NULL DEFAULT false,
    created_at        timestamptz  NOT NULL,
    updated_at        timestamptz  NOT NULL
);

CREATE TABLE social_accounts
(
    id               uuid PRIMARY KEY,
    user_id          uuid         NOT NULL REFERENCES users (id),
    provider         varchar(20)  NOT NULL,
    provider_user_id varchar(255) NOT NULL,
    created_at       timestamptz  NOT NULL,
    CONSTRAINT uq_social_accounts UNIQUE (provider, provider_user_id)
);

CREATE TABLE follows
(
    id          uuid PRIMARY KEY,
    follower_id uuid        NOT NULL REFERENCES users (id),
    followee_id uuid        NOT NULL REFERENCES users (id),
    created_at  timestamptz NOT NULL,
    CONSTRAINT uq_follows UNIQUE (follower_id, followee_id),
    CONSTRAINT ck_follows_not_self CHECK (follower_id <> followee_id)
);

CREATE TABLE contents
(
    id              uuid PRIMARY KEY,
    type            varchar(20)      NOT NULL,
    title           varchar(255)     NOT NULL,
    description     text             NOT NULL,
    thumbnail_url   varchar(500)     NOT NULL,
    created_at      timestamptz      NOT NULL,
    updated_at      timestamptz      NOT NULL,
    review_count    integer          NOT NULL DEFAULT 0,
    watcher_count   bigint           NOT NULL DEFAULT 0,
    average_rating  double precision NOT NULL DEFAULT 0.0,
    deleted_at      timestamptz,
    external_id     varchar(100),
    external_source varchar(20)      NOT NULL,
    CONSTRAINT uq_contents_external UNIQUE (external_source, external_id)
);

CREATE TABLE tags
(
    content_id uuid        NOT NULL REFERENCES contents (id),
    name       varchar(50) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (content_id, name)
);

CREATE TABLE reviews
(
    id         uuid PRIMARY KEY,
    content_id uuid             NOT NULL REFERENCES contents (id),
    author_id  uuid             NOT NULL REFERENCES users (id),
    text       text             NOT NULL,
    rating     double precision NOT NULL,
    created_at timestamptz      NOT NULL,
    updated_at timestamptz      NOT NULL,
    CONSTRAINT uq_reviews UNIQUE (content_id, author_id)
);

-- 시청 세션을 DB에 넣어 user_id가 unique가 됨. redis로 변경될 경우, 테이블 제거.
CREATE TABLE watching_sessions
(
    id         uuid PRIMARY KEY,
    user_id    uuid        NOT NULL UNIQUE REFERENCES users (id),
    content_id uuid        NOT NULL REFERENCES contents (id),
    created_at timestamptz NOT NULL
);

CREATE TABLE playlists
(
    id               uuid PRIMARY KEY,
    owner_id         uuid         NOT NULL REFERENCES users (id),
    title            varchar(100) NOT NULL,
    description      varchar(500) NOT NULL,
    subscriber_count bigint       NOT NULL DEFAULT 0,
    created_at       timestamptz  NOT NULL,
    updated_at       timestamptz  NOT NULL
);

CREATE TABLE playlist_contents
(
    id          uuid PRIMARY KEY,
    playlist_id uuid        NOT NULL REFERENCES playlists (id),
    content_id  uuid        NOT NULL REFERENCES contents (id),
    created_at  timestamptz NOT NULL,
    CONSTRAINT uq_playlist_contents UNIQUE (playlist_id, content_id)
);

CREATE TABLE subscriptions
(
    id          uuid PRIMARY KEY,
    user_id     uuid        NOT NULL REFERENCES users (id),
    playlist_id uuid        NOT NULL REFERENCES playlists (id),
    created_at  timestamptz NOT NULL,
    CONSTRAINT uq_subscriptions UNIQUE (user_id, playlist_id)
);

CREATE TABLE conversations
(
    id              uuid PRIMARY KEY,
    user1_id        uuid        NOT NULL REFERENCES users (id),
    user2_id        uuid        NOT NULL REFERENCES users (id),
    created_at      timestamptz NOT NULL,
    last_message_id uuid,
    last_message_at timestamptz,
    CONSTRAINT uq_conversations UNIQUE (user1_id, user2_id),
    CONSTRAINT ck_conversations_order CHECK (user1_id < user2_id)
);

CREATE TABLE direct_messages
(
    id              uuid PRIMARY KEY,
    conversation_id uuid        NOT NULL REFERENCES conversations (id),
    sender_id       uuid        NOT NULL REFERENCES users (id),
    receiver_id     uuid        NOT NULL REFERENCES users (id),
    created_at      timestamptz NOT NULL,
    content         text        NOT NULL,
    is_read         boolean     NOT NULL DEFAULT false
);

CREATE TABLE notifications
(
    id          uuid PRIMARY KEY,
    receiver_id uuid         NOT NULL REFERENCES users (id),
    title       varchar(255) NOT NULL,
    content     text         NOT NULL,
    level       varchar(20)  NOT NULL DEFAULT 'INFO',
    created_at  timestamptz  NOT NULL,
    event_id    varchar(100),
    CONSTRAINT uq_notifications_event UNIQUE (event_id, receiver_id)
);

-- 인덱스 (PK·UNIQUE가 이미 처리하는 조회는 제외)
CREATE INDEX idx_social_accounts_user ON social_accounts (user_id);
CREATE INDEX idx_follows_followee ON follows (followee_id);
CREATE INDEX idx_watching_sessions_content ON watching_sessions (content_id);
CREATE INDEX idx_playlists_owner ON playlists (owner_id);
CREATE INDEX idx_playlist_contents_content ON playlist_contents (content_id);
CREATE INDEX idx_subscriptions_playlist ON subscriptions (playlist_id);
CREATE INDEX idx_conversations_user2 ON conversations (user2_id);
CREATE INDEX idx_direct_messages_list ON direct_messages (conversation_id, created_at);
CREATE INDEX idx_notifications_list ON notifications (receiver_id, created_at);
