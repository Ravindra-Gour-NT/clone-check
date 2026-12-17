CREATE TABLE control_departments (
    control_id BIGINT NOT NULL,
    department_id BIGINT NOT NULL,
    PRIMARY KEY (control_id, department_id),
    CONSTRAINT fk_control_departments_control
        FOREIGN KEY (control_id) REFERENCES controls(control_id) ON DELETE CASCADE,
    CONSTRAINT fk_control_departments_department
        FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE
);

CREATE INDEX idx_control_departments_department_id
    ON control_departments(department_id);
