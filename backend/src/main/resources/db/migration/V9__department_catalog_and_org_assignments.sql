-- Support reusable global departments and organization-specific assignments.

CREATE TABLE organization_departments (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    department_id BIGINT NOT NULL,
    head_user_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_org_departments_org_department
        UNIQUE (organization_id, department_id),
    CONSTRAINT fk_org_departments_organization
        FOREIGN KEY (organization_id)
            REFERENCES organizations(id) ON DELETE CASCADE,
    CONSTRAINT fk_org_departments_department
        FOREIGN KEY (department_id)
            REFERENCES departments(id) ON DELETE CASCADE,
    CONSTRAINT fk_org_departments_head_user
        FOREIGN KEY (head_user_id)
            REFERENCES users(user_id) ON DELETE SET NULL
);

CREATE INDEX idx_org_departments_department_id
    ON organization_departments(department_id);

CREATE INDEX idx_org_departments_head_user_id
    ON organization_departments(head_user_id);

ALTER TABLE departments
    ALTER COLUMN organization_id DROP NOT NULL;

ALTER TABLE departments
    DROP CONSTRAINT IF EXISTS check_dept_org_match;

CREATE UNIQUE INDEX uq_departments_global_name
    ON departments (LOWER(BTRIM(name)))
    WHERE organization_id IS NULL;

CREATE UNIQUE INDEX uq_departments_custom_name_per_org
    ON departments (organization_id, LOWER(BTRIM(name)))
    WHERE organization_id IS NOT NULL;

CREATE FUNCTION validate_organization_department()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    department_organization_id BIGINT;
    head_organization_id BIGINT;
BEGIN
    SELECT organization_id
    INTO department_organization_id
    FROM departments
    WHERE id = NEW.department_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Department % does not exist', NEW.department_id
            USING ERRCODE = 'foreign_key_violation';
    END IF;

    IF department_organization_id IS NOT NULL
       AND department_organization_id <> NEW.organization_id THEN
        RAISE EXCEPTION 'Department % is not available to organization %',
            NEW.department_id, NEW.organization_id
            USING ERRCODE = 'check_violation';
    END IF;

    IF NEW.head_user_id IS NOT NULL THEN
        SELECT organization_id
        INTO head_organization_id
        FROM users
        WHERE user_id = NEW.head_user_id;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Department head user % does not exist',
                NEW.head_user_id
                USING ERRCODE = 'foreign_key_violation';
        END IF;

        IF head_organization_id IS DISTINCT FROM NEW.organization_id THEN
            RAISE EXCEPTION 'Department head user % does not belong to organization %',
                NEW.head_user_id, NEW.organization_id
                USING ERRCODE = 'check_violation';
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_validate_organization_department
    BEFORE INSERT OR UPDATE OF organization_id, department_id, head_user_id
    ON organization_departments
    FOR EACH ROW
    EXECUTE FUNCTION validate_organization_department();

INSERT INTO organization_departments (
    organization_id,
    department_id,
    head_user_id
)
SELECT
    d.organization_id,
    d.id,
    CASE
        WHEN u.organization_id = d.organization_id THEN d.head_user_id
        ELSE NULL
    END
FROM departments d
LEFT JOIN users u ON u.user_id = d.head_user_id
WHERE d.organization_id IS NOT NULL;
