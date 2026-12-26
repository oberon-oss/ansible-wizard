CREATE TABLE auth_security_settings (
    id SMALLINT PRIMARY KEY,
    argon2_type INTEGER NOT NULL,
    argon2_version INTEGER NOT NULL,
    argon2_iterations INTEGER NOT NULL,
    argon2_memory_limit INTEGER NOT NULL,
    argon2_parallelism INTEGER NOT NULL,
    argon2_salt_length INTEGER NOT NULL,
    argon2_hash_length INTEGER NOT NULL,
    argon2_character_set VARCHAR(64) NOT NULL,
    min_upper_case_letters INTEGER NOT NULL,
    min_lower_case_letters INTEGER NOT NULL,
    min_digits INTEGER NOT NULL,
    min_symbols INTEGER NOT NULL,
    min_password_length INTEGER NOT NULL,
    max_password_length INTEGER NOT NULL
);

INSERT INTO auth_security_settings VALUES (1, 2, 19, 20, 1024, 8, 16, 48, 'UTF-8', 1, 1, 1, 1, 8, 100);