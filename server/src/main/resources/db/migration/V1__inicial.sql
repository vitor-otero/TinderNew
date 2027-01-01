CREATE TABLE users (
    id              uuid PRIMARY KEY,
    email           text NOT NULL UNIQUE CHECK (email = lower(email)),
    password_hash   text NOT NULL,
    name            text NOT NULL,
    birth_date      date NOT NULL,
    gender          text NOT NULL,
    interested_in   text[] NOT NULL,
    bio             text NOT NULL DEFAULT '',
    city            text NOT NULL DEFAULT '',
    interests       text[] NOT NULL DEFAULT '{}',
    min_age         int NOT NULL DEFAULT 18,
    max_age         int NOT NULL DEFAULT 99,
    max_distance_km int NOT NULL DEFAULT 100,
    visible         boolean NOT NULL DEFAULT true,
    -- Arredondadas para ~1 km antes de gravar.
    latitude        double precision,
    longitude       double precision,
    created_at      timestamptz NOT NULL DEFAULT now(),
    last_active_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE sessions (
    token_hash text PRIMARY KEY,
    user_id    uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);
CREATE INDEX sessions_user ON sessions (user_id);

CREATE TABLE photos (
    id       uuid PRIMARY KEY,
    user_id  uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    position int NOT NULL
);
CREATE INDEX photos_user ON photos (user_id, position);

CREATE TABLE swipes (
    swiper_id  uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    target_id  uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    action     text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (swiper_id, target_id)
);
CREATE INDEX swipes_target ON swipes (target_id, action);

CREATE TABLE matches (
    id         uuid PRIMARY KEY,
    user_a     uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    user_b     uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_a, user_b),
    CHECK (user_a < user_b)
);
CREATE INDEX matches_b ON matches (user_b);

CREATE TABLE messages (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    match_id   uuid NOT NULL REFERENCES matches ON DELETE CASCADE,
    sender_id  uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    text       text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    read_at    timestamptz
);
CREATE INDEX messages_match ON messages (match_id, id);

CREATE TABLE blocks (
    blocker_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    blocked_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    PRIMARY KEY (blocker_id, blocked_id)
);
CREATE INDEX blocks_blocked ON blocks (blocked_id);

-- As denúncias ficam guardadas mesmo que uma das contas seja apagada.
CREATE TABLE reports (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reporter_id uuid REFERENCES users ON DELETE SET NULL,
    reported_id uuid REFERENCES users ON DELETE SET NULL,
    reason      text NOT NULL,
    details     text NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now()
);

-- Distância aproximada em km (haversine). NULL quando falta a localização de alguém.
CREATE FUNCTION distance_km(lat1 float8, lon1 float8, lat2 float8, lon2 float8) RETURNS float8
-- STRICT: least() ignora NULL, e sem isso quem não tem localização ficaria do outro lado do mundo.
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE AS $$
    SELECT 2 * 6371 * asin(least(1, sqrt(
        power(sin(radians(lat2 - lat1) / 2), 2) +
        cos(radians(lat1)) * cos(radians(lat2)) * power(sin(radians(lon2 - lon1) / 2), 2))))
$$;
