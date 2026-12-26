CREATE TABLE stimulus_audio_cache (
    cache_key text PRIMARY KEY,
    audio bytea NOT NULL CHECK (octet_length(audio) BETWEEN 44 AND 2097152)
);

CREATE TABLE attempt_audio_playback (
    attempt_id uuid NOT NULL REFERENCES attempt(id) ON DELETE CASCADE,
    stimulus_id uuid NOT NULL REFERENCES stimulus_version(id),
    played integer NOT NULL CHECK (played BETWEEN 1 AND 2),
    PRIMARY KEY (attempt_id, stimulus_id)
);
