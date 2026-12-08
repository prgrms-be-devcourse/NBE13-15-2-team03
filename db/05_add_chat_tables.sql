-- 채팅 테이블이 없는 DB 용 (01_schema.sql 로 새로 만든 DB 에는 이미 있다). 여러 번 실행해도 결과가 같다.
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS chat_room (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    accommodation_id     BIGINT       NOT NULL,
    guest_id             BIGINT       NOT NULL,
    host_id              BIGINT       NOT NULL,
    guest_last_read_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '게스트가 마지막으로 읽은 메시지 id',
    host_last_read_id    BIGINT       NOT NULL DEFAULT 0 COMMENT '호스트가 마지막으로 읽은 메시지 id',
    last_message_content VARCHAR(50)  NULL COMMENT '목록 미리보기 (앞 50자)',
    last_message_at      DATETIME(6)  NULL COMMENT 'NULL = 아직 메시지 없음',
    created_at           DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_chat_room UNIQUE (accommodation_id, guest_id),
    INDEX idx_chat_room_guest (guest_id, last_message_at),
    INDEX idx_chat_room_host (host_id, last_message_at),
    CONSTRAINT fk_chat_room_accommodation FOREIGN KEY (accommodation_id) REFERENCES accommodation (id),
    CONSTRAINT fk_chat_room_guest FOREIGN KEY (guest_id) REFERENCES users (id),
    CONSTRAINT fk_chat_room_host FOREIGN KEY (host_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS chat_message (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    room_id    BIGINT       NOT NULL,
    sender_id  BIGINT       NOT NULL,
    content    VARCHAR(500) NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_chat_message_room FOREIGN KEY (room_id) REFERENCES chat_room (id),
    CONSTRAINT fk_chat_message_sender FOREIGN KEY (sender_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
