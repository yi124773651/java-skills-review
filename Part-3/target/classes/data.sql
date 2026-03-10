-- data.sql —— 初始测试数据

INSERT INTO `user` (id, user_name, email, age, status, version, deleted, create_time, update_time)
VALUES
(1, 'Tom',     'tom@example.com',     25, 'ACTIVE',   1, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(2, 'Jerry',   'jerry@example.com',   30, 'ACTIVE',   1, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(3, 'Alice',   'alice@example.com',   22, 'INACTIVE', 1, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(4, 'Bob',     'bob@example.com',     28, 'ACTIVE',   1, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(5, 'Charlie', 'charlie@example.com', 35, 'ACTIVE',   1, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
