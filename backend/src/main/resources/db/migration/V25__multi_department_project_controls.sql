-- V25: Option B multi-department control assignments.
-- Allows the same control (control_library_id) in the same project to have one independent
-- project_controls row per department (each with its own collector, evidence, status, and lock),
-- while preventing duplicate rows for the same (project, control, department).

CREATE UNIQUE INDEX IF NOT EXISTS uk_project_control_library_dept
    ON project_controls (project_id, control_library_id, COALESCE(assigned_dept_id, -1));
