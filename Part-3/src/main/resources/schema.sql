-- schema.sql —— H2 建表脚本

CREATE TABLE IF NOT EXISTS `user` (
    id          BIGINT       PRIMARY KEY,
    user_name   VARCHAR(50)  NOT NULL,
    email       VARCHAR(100),
    age         INT,
    status      VARCHAR(20)  DEFAULT 'ACTIVE',
    version     INT          DEFAULT 1,
    deleted     INT          DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP
);
