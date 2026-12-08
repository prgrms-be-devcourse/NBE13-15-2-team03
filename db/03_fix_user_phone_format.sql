SET NAMES utf8mb4;

-- 수정 전 02_seed.sql 로 채운 DB 용. users.phone 의 하이픈을 지워 숫자만 10~11자리로 맞춘다 (여러 번 실행해도 결과가 같다)
UPDATE users
SET phone = REPLACE(phone, '-', '')
WHERE phone LIKE '%-%';
