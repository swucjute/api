-- Apply once AFTER worship-summary-pipeline.sql and worship-summary-metadata.sql.
-- Stop API writers/workers while applying. Back up first. MariaDB DDL commits implicitly.
-- Preflight: this query MUST return zero rows before adding the unique constraint.
-- Deleted worships intentionally reserve the video ID to prevent automatic resurrection.
SELECT BINARY youtube_video_id AS video_id, COUNT(*) AS duplicate_count
FROM worships WHERE youtube_video_id IS NOT NULL
GROUP BY BINARY youtube_video_id HAVING COUNT(*) > 1;
-- If duplicates exist, reconcile the worships and dependent records manually before proceeding.
-- This script never silently deletes or merges existing worships.
ALTER TABLE worships
  MODIFY COLUMN youtube_video_id VARCHAR(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL,
  ADD CONSTRAINT uk_worships_youtube_video_id UNIQUE (youtube_video_id);

CREATE TABLE youtube_discovery_state (
  id BIGINT NOT NULL,
  next_run_at DATETIME(6) NULL,
  last_started_at DATETIME(6) NULL,
  last_completed_at DATETIME(6) NULL,
  lease_until DATETIME(6) NULL,
  lease_token VARCHAR(36) NULL,
  last_error VARCHAR(80) NULL,
  requested BIT NOT NULL DEFAULT 0,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
-- Singleton lock + durable schedule state. Application startup also inserts this row if absent.
INSERT INTO youtube_discovery_state (id, requested) VALUES (1, 0);

CREATE TABLE youtube_discoveries (
  video_id VARCHAR(11) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
  channel_id VARCHAR(50) NOT NULL,
  youtube_title TEXT NOT NULL,
  worship_at DATETIME(6) NOT NULL,
  published_at DATETIME(6) NOT NULL,
  first_seen_at DATETIME(6) NOT NULL,
  last_checked_at DATETIME(6) NOT NULL,
  state VARCHAR(30) NOT NULL,
  reason VARCHAR(80) NULL,
  worship_id BIGINT NULL,
  checks INT NOT NULL DEFAULT 0,
  PRIMARY KEY (video_id),
  KEY idx_youtube_discovery_state (state, first_seen_at),
  CONSTRAINT fk_youtube_discovery_worship FOREIGN KEY (worship_id) REFERENCES worships (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
