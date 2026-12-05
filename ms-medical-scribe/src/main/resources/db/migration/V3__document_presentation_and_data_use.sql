ALTER TABLE scribe_jobs ADD COLUMN report_template VARCHAR(20) NOT NULL DEFAULT 'CONSULTATION';
ALTER TABLE scribe_jobs ADD COLUMN fictitious_data_confirmed_at TIMESTAMP(6) NULL;