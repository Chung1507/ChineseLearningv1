ALTER TABLE app_user ADD COLUMN session_generation bigint NOT NULL DEFAULT 0;
CREATE TABLE system_setting (
    id integer PRIMARY KEY CHECK (id = 1),
    revision integer NOT NULL DEFAULT 0,
    policy jsonb
);
INSERT INTO system_setting(id) VALUES (1);
CREATE TABLE audit_event (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id uuid REFERENCES app_user(id) ON DELETE SET NULL,
    account_target_id uuid REFERENCES app_user(id) ON DELETE SET NULL,
    action text NOT NULL,
    metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX audit_event_created_idx ON audit_event(created_at);
CREATE INDEX guest_session_last_active_idx ON guest_session(last_active_at, id);
ALTER TABLE attempt_audio_playback DROP CONSTRAINT attempt_audio_playback_played_check;
ALTER TABLE attempt_audio_playback ADD CHECK (played BETWEEN 1 AND 5);
