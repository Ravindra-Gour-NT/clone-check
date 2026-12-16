ALTER TABLE projects
    ADD COLUMN IF NOT EXISTS department_review_complete BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE projects p
SET department_review_complete = TRUE
WHERE EXISTS (
    SELECT 1
    FROM project_controls pc
    WHERE pc.project_id = p.id
      AND pc.is_disabled = FALSE
      AND pc.assigned_dept_id IS NOT NULL
)
AND NOT EXISTS (
    SELECT 1
    FROM project_controls pc
    WHERE pc.project_id = p.id
      AND pc.is_disabled = FALSE
      AND pc.assigned_dept_id IS NOT NULL
      AND pc.current_status NOT IN (
          'DEPT_ACCEPTED',
          'ORG_REVIEW',
          'INTERNAL_ACCEPTED',
          'EXTERNAL_REVIEW',
          'EXTERNAL_ACCEPTED',
          'FINALIZED'
      )
);
