-- Create addresses table
CREATE TABLE addresses (
                           id BIGSERIAL PRIMARY KEY,
                           organization_id BIGINT NOT NULL UNIQUE,
                           address_line VARCHAR(255) NOT NULL,
                           city VARCHAR(100) NOT NULL,
                           state VARCHAR(100),
                           country VARCHAR(100) NOT NULL,
                           zip_pin_code VARCHAR(20),
                           created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                           updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                           CONSTRAINT fk_addresses_organization
                               FOREIGN KEY (organization_id)
                                   REFERENCES organizations(id)
                                   ON DELETE CASCADE
);
-- Create contacts table
CREATE TABLE contacts (
                          id BIGSERIAL PRIMARY KEY,
                          organization_id BIGINT NOT NULL UNIQUE,
                          name VARCHAR(200) NOT NULL,
                          email VARCHAR(255),
                          phone VARCHAR(30),
                          created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                          updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                          CONSTRAINT fk_contacts_organization
                              FOREIGN KEY (organization_id)
                                  REFERENCES organizations(id)
                                  ON DELETE CASCADE
);


ALTER TABLE users DROP CONSTRAINT users_role_check;

ALTER TABLE users ADD CONSTRAINT users_role_check
    CHECK (role IN (
                    'ADMIN',
                    'PORTAL_ADMIN',
                    'ORG_ADMIN',
                    'DEPARTMENT_HEAD',
                    'DEPT_INTERNAL_AUDITOR',
                    'ORG_INTERNAL_AUDITOR',
                    'CONTRIBUTOR',
                    'EVIDENCE_COLLECTOR',
                    'EXTERNAL_AUDITOR'
        ));