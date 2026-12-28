CREATE TABLE auth_security_settings
(
    id                     SMALLINT PRIMARY KEY,
    version                BIGINT                   NOT NULL DEFAULT 0,
    argon2_type            INTEGER                  NOT NULL,
    argon2_version         INTEGER                  NOT NULL,
    argon2_iterations      INTEGER                  NOT NULL,
    argon2_memory_limit    INTEGER                  NOT NULL,
    argon2_parallelism     INTEGER                  NOT NULL,
    argon2_salt_length     INTEGER                  NOT NULL,
    argon2_hash_length     INTEGER                  NOT NULL,
    argon2_character_set   VARCHAR(64)              NOT NULL,
    min_upper_case_letters INTEGER                  NOT NULL,
    min_lower_case_letters INTEGER                  NOT NULL,
    min_digits             INTEGER                  NOT NULL,
    min_symbols            INTEGER                  NOT NULL,
    min_password_length    INTEGER                  NOT NULL,
    max_password_length    INTEGER                  NOT NULL,
    lower_case_characters  TEXT                     NOT NULL,
    upper_case_characters  TEXT                     NOT NULL,
    digits_characters      TEXT                     NOT NULL,
    symbols_characters     TEXT                     NOT NULL,
    updated_at             TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by             VARCHAR(255)             NOT NULL DEFAULT 'system'
);

INSERT INTO auth_security_settings (id, argon2_type, argon2_version, argon2_iterations, argon2_memory_limit, argon2_parallelism,
                                    argon2_salt_length, argon2_hash_length, argon2_character_set, min_upper_case_letters,
                                    min_lower_case_letters, min_digits, min_symbols, min_password_length, max_password_length,
                                    lower_case_characters, upper_case_characters, digits_characters, symbols_characters)
VALUES (1, 2, 19, 20, 1024, 8, 16, 48, 'UTF-8', 1, 1, 1, 1, 8, 25,
        'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', '012345678', '!#$%&*+,-./:;<=>?^_~');