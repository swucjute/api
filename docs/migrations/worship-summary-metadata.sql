-- Apply once after worship-summary-pipeline.sql, before deploying sermon-v2.
-- Existing versions remain unchanged; metadata is populated on subsequent AI runs.
ALTER TABLE worship_summary_versions
  ADD COLUMN youtube_title TEXT NULL,
  ADD COLUMN sermon_title TEXT NULL,
  ADD COLUMN verse_reference TEXT NULL,
  ADD COLUMN preacher_name TEXT NULL;
