CREATE TABLE users (
    id uuid PRIMARY KEY, email varchar(255) NOT NULL UNIQUE, password_hash varchar(255) NOT NULL,
    password_enabled boolean NOT NULL DEFAULT true, display_name varchar(255) NOT NULL,
    avatar_url varchar(255), google_subject varchar(255), current_energy_level varchar(255) NOT NULL,
    created_at timestamptz, updated_at timestamptz
);
CREATE UNIQUE INDEX idx_users_google_subject ON users (google_subject);
CREATE TABLE boards (
    id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id), title varchar(255) NOT NULL,
    icon varchar(255) NOT NULL, color_theme varchar(255), is_archived boolean NOT NULL,
    position integer NOT NULL, created_at timestamptz, updated_at timestamptz
);
CREATE INDEX idx_boards_user ON boards(user_id);
CREATE TABLE tasks (
    id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id), board_id uuid REFERENCES boards(id),
    title varchar(255) NOT NULL, description text, capture_key varchar(96),
    status varchar(255) NOT NULL, urgency varchar(255) NOT NULL, energy_required varchar(255) NOT NULL,
    deadline timestamptz, deadline_updated_at timestamptz, estimated_minutes integer, position integer,
    created_at timestamptz, completed_at timestamptz, completion_xp_awarded boolean
);
CREATE INDEX idx_tasks_user ON tasks(user_id);
CREATE INDEX idx_tasks_board ON tasks(board_id);
CREATE UNIQUE INDEX idx_user_single_active_doing ON tasks(user_id) WHERE status = 'DOING';
CREATE TABLE subtasks (
    id uuid PRIMARY KEY, task_id uuid NOT NULL REFERENCES tasks(id), title varchar(255) NOT NULL,
    estimated_minutes integer, energy_level varchar(255), step_order integer, is_completed boolean,
    completed_at timestamptz, completion_xp_awarded boolean
);
CREATE INDEX idx_subtasks_task ON subtasks(task_id);
CREATE TABLE focus_sessions (
    id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id), task_id uuid REFERENCES tasks(id),
    duration_minutes integer NOT NULL, is_completed boolean NOT NULL, completed_at timestamptz,
    created_at timestamptz NOT NULL, client_session_key varchar(96), earned_xp integer
);
CREATE UNIQUE INDEX idx_focus_sessions_user_client_key ON focus_sessions(user_id, client_session_key)
    WHERE client_session_key IS NOT NULL;
CREATE INDEX idx_focus_sessions_user_created ON focus_sessions(user_id, created_at);
CREATE TABLE streak_histories (
    id uuid PRIMARY KEY, user_id uuid NOT NULL UNIQUE REFERENCES users(id), current_streak integer NOT NULL,
    longest_streak integer NOT NULL, freeze_credits integer NOT NULL, last_active_date date,
    last_protected_date date, streak_state varchar(255) NOT NULL, total_xp integer NOT NULL,
    current_level integer NOT NULL, updated_at timestamptz NOT NULL
);
CREATE TABLE calendar_connections (
    user_id uuid PRIMARY KEY REFERENCES users(id), google_subject varchar(255) NOT NULL,
    calendar_id varchar(255) NOT NULL, encrypted_refresh_token text, last_synced_at timestamptz,
    requires_reconnect boolean NOT NULL
);
-- Capture keys intentionally use strings because the JDBC capture repository binds strings on both engines.
CREATE TABLE task_captures (
    owner_id varchar(36) NOT NULL, capture_key varchar(96) NOT NULL, task_id varchar(36),
    PRIMARY KEY(owner_id, capture_key)
);
CREATE TABLE refresh_tokens (
    id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id), token_hash varchar(64) NOT NULL,
    expires_at timestamptz NOT NULL
);
CREATE INDEX idx_refresh_user ON refresh_tokens(user_id);
CREATE TABLE password_reset_tokens (
    user_id uuid PRIMARY KEY REFERENCES users(id), token_hash varchar(64) NOT NULL,
    purpose varchar(255) NOT NULL, expires_at timestamptz NOT NULL, sent_at timestamptz NOT NULL,
    attempts integer NOT NULL
);
