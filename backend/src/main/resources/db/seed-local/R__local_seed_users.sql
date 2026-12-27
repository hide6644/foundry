INSERT INTO app_user (
    id,
    username,
    password,
    first_name,
    last_name,
    email,
    account_enabled,
    account_locked,
    locked_until,
    account_expired_date,
    credentials_expired_date,
    version,
    create_user,
    create_date,
    update_user,
    update_date
) VALUES
    (-1, 'administrator', '{bcrypt}$2a$10$yaQ597EfbNuAUARw28gp4OfMLPgFI4xHD/6k.fOHepTa8bywIKuhC', 'admin', NULL, 'admin@foo.bar', TRUE, FALSE, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL),
    (-2, 'normaluser', '{bcrypt}$2a$10$/VCEQ8D6Pl1fbHGU3A2x4eVYQ/4zbmpu8lT8/76V0Pet653qyAfwG', 'user', NULL, 'user@foo.bar', TRUE, FALSE, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL)
ON CONFLICT DO NOTHING;

INSERT INTO user_role (user_id, role_name) VALUES
    (-1, 'ROLE_ADMIN'),
    (-2, 'ROLE_USER')
ON CONFLICT DO NOTHING;
