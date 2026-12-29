-- 로컬에서만 만드는 테스트 계정. 비밀번호는 둘 다 homerun2026
-- shortcut: 구단 데이터가 아직 없어 임시 구단을 쓴다. 구단 목록 API에서 실제 구단을 넣으면 바꾼다
INSERT IGNORE INTO teams (id, name, code, mascot_image_url)
VALUES (9999, '테스트 구단', 'TEST', 'https://example.com/mascot.png');

INSERT IGNORE INTO users (email, password, provider, nickname, team_id, terms_agreed_at, privacy_agreed_at, created_at, updated_at)
VALUES ('test@homerun.com', '$2a$10$OAMHuMy7eYkLaTR8BLIL/.yOw1SGzAQGYrP4crsl18xdTOPvoYWkK', 'EMAIL', '테스트', 9999, NOW(), NOW(), NOW(), NOW()),
       ('new@homerun.com', '$2a$10$OAMHuMy7eYkLaTR8BLIL/.yOw1SGzAQGYrP4crsl18xdTOPvoYWkK', 'EMAIL', NULL, NULL, NOW(), NOW(), NOW(), NOW());
