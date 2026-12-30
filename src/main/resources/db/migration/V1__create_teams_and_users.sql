CREATE TABLE teams (
    id               BIGINT       NOT NULL,
    name             VARCHAR(20)  NOT NULL,
    code             VARCHAR(15)  NOT NULL,
    mascot_image_url VARCHAR(500) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_teams_code (code)
);

-- 기본 collation은 대소문자를 구분하지 않아서 nickname만 따로 지정한다
CREATE TABLE users (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    email               VARCHAR(255),
    password            VARCHAR(255),
    provider            VARCHAR(15)  NOT NULL,
    provider_id         VARCHAR(255),
    nickname            VARCHAR(10) COLLATE utf8mb4_0900_as_cs,
    team_id             BIGINT,
    nickname_changed_at DATETIME,
    team_changed_at     DATETIME,
    terms_agreed_at     DATETIME     NOT NULL,
    privacy_agreed_at   DATETIME     NOT NULL,
    created_at          DATETIME     NOT NULL,
    updated_at          DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    UNIQUE KEY uk_users_provider (provider, provider_id),
    UNIQUE KEY uk_users_nickname (nickname),
    CONSTRAINT fk_users_team FOREIGN KEY (team_id) REFERENCES teams (id)
);
