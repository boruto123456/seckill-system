CREATE TABLE product (
    id          BIGINT          PRIMARY KEY AUTO_INCREMENT,
    name        VARCHAR(255)    NOT NULL,
    price       DECIMAL(10,2)   NOT NULL,
    stock       INT             DEFAULT 0,
    version     INT             DEFAULT 0,
    start_time  DATETIME        DEFAULT NULL,
    end_time    DATETIME        DEFAULT NULL,
    create_time DATETIME        DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE user (
    id          BIGINT          PRIMARY KEY AUTO_INCREMENT,
    username    VARCHAR(255)    NOT NULL UNIQUE,
    password    VARCHAR(255)    NOT NULL,
    phone       VARCHAR(20)     DEFAULT NULL,
    create_time DATETIME        DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE `order` (
    id          BIGINT          PRIMARY KEY AUTO_INCREMENT,
    user_id     BIGINT          NOT NULL,
    product_id  BIGINT          NOT NULL,
    price       DECIMAL(10,2)   NOT NULL,
    status      INT             DEFAULT 0,
    create_time DATETIME        DEFAULT CURRENT_TIMESTAMP
);
