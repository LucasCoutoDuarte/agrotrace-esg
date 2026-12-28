CREATE TABLE user_accounts (
    username            VARCHAR(50)                 NOT NULL,
    password_hash       VARCHAR(100)                NOT NULL,
    role                VARCHAR(20)                 NOT NULL,
    active              BOOLEAN                     NOT NULL,
    created_at          TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    password_changed_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_user_accounts PRIMARY KEY (username)
);
