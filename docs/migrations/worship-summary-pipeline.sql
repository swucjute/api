-- MariaDB 10.11+, additive migration. Run once, with application workers stopped.
-- Apply to the legacy schema. The updated consolidated schema-final.sql already contains these tables.
-- Do not drop legacy worship_summaries/worship_summary_logs or Mongo worship_transcripts.
-- All Instant fields below are UTC. Local worship_at values use Asia/Seoul.
CREATE TABLE worship_summary_jobs (
  id VARCHAR(36) NOT NULL PRIMARY KEY,
  worship_id BIGINT NOT NULL,
  video_id VARCHAR(50) NOT NULL,
  generation BIGINT NOT NULL,
  editorial_revision BIGINT NOT NULL,
  model VARCHAR(100) NOT NULL,
  provider VARCHAR(30) NOT NULL,
  requested_by VARCHAR(100) NOT NULL,
  state VARCHAR(20) NOT NULL,
  stage VARCHAR(30) NOT NULL,
  attempts INT NOT NULL,
  next_run_at DATETIME(6) NOT NULL,
  lease_until DATETIME(6),
  lease_token VARCHAR(36),
  error_code VARCHAR(50),
  transcript_doc_id VARCHAR(50),
  start_ms BIGINT,
  end_ms BIGINT,
  input_tokens BIGINT NOT NULL,
  output_tokens BIGINT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  completed_at DATETIME(6),
  KEY idx_summary_job_due (state,next_run_at),
  KEY idx_summary_job_worship (worship_id,created_at),
  CONSTRAINT fk_summary_job_worship FOREIGN KEY (worship_id) REFERENCES worships(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE worship_summary_versions (
  id VARCHAR(36) NOT NULL PRIMARY KEY,
  worship_id BIGINT NOT NULL,
  generation BIGINT NOT NULL,
  job_id VARCHAR(36),
  sermon_summary TEXT NOT NULL,
  prayer_summary TEXT,
  prayer_topics TEXT,
  source VARCHAR(30) NOT NULL,
  model VARCHAR(100),
  created_by VARCHAR(100) NOT NULL,
  transcript_doc_id VARCHAR(50),
  start_ms BIGINT,
  end_ms BIGINT,
  prompt_version VARCHAR(30) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  UNIQUE KEY uk_summary_version_job (job_id),
  KEY idx_summary_version_worship (worship_id,created_at),
  CONSTRAINT fk_summary_version_worship FOREIGN KEY (worship_id) REFERENCES worships(id),
  CONSTRAINT fk_summary_version_job FOREIGN KEY (job_id) REFERENCES worship_summary_jobs(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE worship_summary_controls (
  worship_id BIGINT NOT NULL PRIMARY KEY,
  active_job_id VARCHAR(36),
  published_version_id VARCHAR(36),
  generation BIGINT NOT NULL DEFAULT 0,
  editorial_revision BIGINT NOT NULL DEFAULT 0,
  CONSTRAINT fk_summary_control_worship FOREIGN KEY (worship_id) REFERENCES worships(id),
  CONSTRAINT fk_summary_control_job FOREIGN KEY (active_job_id) REFERENCES worship_summary_jobs(id),
  CONSTRAINT fk_summary_control_version FOREIGN KEY (published_version_id) REFERENCES worship_summary_versions(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Carry legacy nonempty summaries forward. Only legacy DONE results become public pointers.
-- Legacy transcript IDs refer to the OLD Mongo collection, so keep them in the legacy table.
-- The new transcript endpoint is available for new pipeline versions only.
INSERT INTO worship_summary_versions
(id,worship_id,generation,sermon_summary,prayer_summary,prayer_topics,source,model,created_by,prompt_version,created_at)
SELECT UUID(),worship_id,0,sermon_summary,prayer_summary,prayer_topics,
       COALESCE(source,'MANUAL'),model,'MIGRATION','legacy',created_at
FROM worship_summaries WHERE sermon_summary IS NOT NULL AND TRIM(sermon_summary) <> '';
INSERT INTO worship_summary_controls (worship_id,published_version_id,generation,editorial_revision)
SELECT v.worship_id,CASE WHEN s.status='DONE' THEN v.id ELSE NULL END,0,1
FROM worship_summary_versions v JOIN worship_summaries s ON s.worship_id=v.worship_id
WHERE v.created_by='MIGRATION';
