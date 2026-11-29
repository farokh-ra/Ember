-- Stage 21 slice 2: keep the display name of an imported file so the local
-- library can list it before a publication adopts the bytes. The metadata row
-- is removed when a publication, replica, or download takes ownership.

CREATE TABLE local_imports (
    content_id TEXT PRIMARY KEY,
    display_name TEXT NOT NULL CHECK (length(display_name) BETWEEN 1 AND 255),
    imported_at INTEGER NOT NULL CHECK (imported_at >= 0),
    FOREIGN KEY (content_id) REFERENCES contents (content_id) ON DELETE CASCADE
) STRICT;

CREATE INDEX local_imports_imported_idx ON local_imports (imported_at DESC, content_id);
