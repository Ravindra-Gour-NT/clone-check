-- =====================================================
-- V13: Store the project template description
-- =====================================================
-- The template drawer and ProjectTemplateRequest already accept a description,
-- but project_templates had no column for it, so it was silently dropped.
-- Additive only: existing rows get NULL.

ALTER TABLE project_templates ADD COLUMN IF NOT EXISTS description TEXT;
