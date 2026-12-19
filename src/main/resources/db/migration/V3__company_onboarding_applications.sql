CREATE TABLE company_onboarding_applications (
    application_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL REFERENCES companies(company_id),
    applicant_user_id UUID NOT NULL REFERENCES users(user_id),
    application_type VARCHAR(20) NOT NULL
        CHECK (application_type IN ('DRIVER', 'DISPATCHER', 'CONTRACTOR')),
    application_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (application_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    dispatcher_phone VARCHAR(30),
    driver_code VARCHAR(40),
    driver_first_name VARCHAR(80),
    driver_last_name VARCHAR(80),
    driver_phone VARCHAR(30),
    driver_email VARCHAR(254),
    license_number VARCHAR(60),
    license_state VARCHAR(50),
    license_country CHAR(2),
    license_expiry_date DATE,
    date_of_birth DATE,
    emergency_contact VARCHAR(160),
    emergency_phone VARCHAR(30),
    truck_number VARCHAR(40),
    truck_vin VARCHAR(17),
    truck_make VARCHAR(80),
    truck_model VARCHAR(80),
    truck_model_year SMALLINT,
    truck_license_plate VARCHAR(20),
    truck_plate_state VARCHAR(50),
    truck_type VARCHAR(40),
    truck_capacity_lbs NUMERIC(12, 2),
    reviewed_by_user_id UUID REFERENCES users(user_id),
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (company_id, application_id)
);

CREATE INDEX idx_onboarding_applications_pending
    ON company_onboarding_applications(company_id, application_status, created_at);

ALTER TABLE company_onboarding_applications ENABLE ROW LEVEL SECURITY;
CREATE POLICY company_isolation ON company_onboarding_applications
    USING (company_id = NULLIF(current_setting('app.current_company_id', true), '')::uuid)
    WITH CHECK (company_id = NULLIF(current_setting('app.current_company_id', true), '')::uuid);

ALTER TABLE notifications
    ADD COLUMN related_onboarding_application_id UUID;
ALTER TABLE notifications
    ADD CONSTRAINT notifications_onboarding_application_fk
    FOREIGN KEY (company_id, related_onboarding_application_id)
    REFERENCES company_onboarding_applications(company_id, application_id);

ALTER TABLE trucks
    ADD COLUMN owner_driver_id UUID;
ALTER TABLE trucks
    ADD CONSTRAINT trucks_owner_driver_fk
    FOREIGN KEY (company_id, owner_driver_id)
    REFERENCES drivers(company_id, driver_id);
