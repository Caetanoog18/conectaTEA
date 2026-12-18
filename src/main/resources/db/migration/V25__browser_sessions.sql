CREATE TABLE browser_sessions (
                                  id UUID PRIMARY KEY,
                                  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                  token_version BIGINT NOT NULL,
                                  school_id UUID REFERENCES institutions(id),
                                  context_id UUID NOT NULL,
                                  access_hash CHAR(64) NOT NULL UNIQUE,
                                  access_until TIMESTAMPTZ NOT NULL,
                                  expires_at TIMESTAMPTZ NOT NULL,
                                  revoked BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_browser_expiry
    ON browser_sessions (expires_at);

CREATE INDEX idx_browser_user
    ON browser_sessions (user_id);

CREATE TABLE browser_refresh_tokens (
                                        token_hash CHAR(64) PRIMARY KEY,
                                        session_id UUID NOT NULL
                                            REFERENCES browser_sessions(id) ON DELETE CASCADE,
                                        consumed BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_refresh_session
    ON browser_refresh_tokens (session_id);