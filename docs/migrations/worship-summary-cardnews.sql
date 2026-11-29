-- Existing databases only; execute once after the previous worship summary migrations.
-- local/dev ddl-auto=update adds these entity columns automatically.
ALTER TABLE worship_summary_versions
    ADD COLUMN weekly_content LONGTEXT NULL,
    ADD COLUMN cardnews_doc_id VARCHAR(50) NULL,
    ADD COLUMN worship_date DATE NULL,
    ADD COLUMN date_source VARCHAR(40) NULL;
-- HTML/SRT are immutable MongoDB worship_summary_cardnews documents, referenced by cardnews_doc_id.
-- Existing published text versions remain readable and are not regenerated automatically.
