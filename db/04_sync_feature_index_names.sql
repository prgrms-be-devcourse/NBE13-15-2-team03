-- 이미 01_schema.sql 로 만든 DB의 인덱스 이름을 엔티티와 맞춘다. 한 번만 실행한다(두 번 실행하면 에러).
ALTER TABLE accommodation_feature RENAME INDEX idx_accommodation_feature TO idx_feature_accommodation;
ALTER TABLE room_feature ADD INDEX idx_feature_room (feature_id, room_id);
