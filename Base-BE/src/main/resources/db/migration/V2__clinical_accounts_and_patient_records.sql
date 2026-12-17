ALTER TABLE app_user ADD COLUMN user_type VARCHAR(20) DEFAULT 'PATIENT';
ALTER TABLE app_user ADD COLUMN requested_user_type VARCHAR(20);
ALTER TABLE app_user ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE;
UPDATE app_user SET user_type = NULL WHERE role = 'ADMIN';
CREATE TABLE patient_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    patient_account_id BIGINT,
    patient_code VARCHAR(80) NOT NULL,
    self_assessment BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_patient_owner FOREIGN KEY (owner_id) REFERENCES app_user(id),
    CONSTRAINT fk_patient_account FOREIGN KEY (patient_account_id) REFERENCES app_user(id),
    CONSTRAINT uq_patient_owner_code UNIQUE (owner_id, patient_code)
);
INSERT INTO patient_record(owner_id,patient_account_id,patient_code,self_assessment,created_at)
    SELECT id,id,CONCAT('SELF_',id),TRUE,created_at FROM app_user;
ALTER TABLE prediction ADD COLUMN patient_id BIGINT;
UPDATE prediction SET patient_id = (SELECT r.id FROM patient_record r WHERE r.owner_id = prediction.user_id AND r.self_assessment = TRUE);
ALTER TABLE prediction MODIFY COLUMN patient_id BIGINT NOT NULL;
ALTER TABLE prediction ADD CONSTRAINT fk_prediction_patient FOREIGN KEY (patient_id) REFERENCES patient_record(id);
CREATE INDEX idx_patient_account ON patient_record(patient_account_id);
CREATE INDEX idx_prediction_patient_created ON prediction(patient_id,created_at);
ALTER TABLE prediction MODIFY COLUMN age INTEGER NULL;
ALTER TABLE prediction MODIFY COLUMN bp NUMERIC(8,2) NULL;
ALTER TABLE prediction MODIFY COLUMN htn VARCHAR(3) NULL;
ALTER TABLE prediction MODIFY COLUMN dm VARCHAR(3) NULL;
ALTER TABLE prediction MODIFY COLUMN cad VARCHAR(3) NULL;
ALTER TABLE prediction MODIFY COLUMN appet VARCHAR(4) NULL;
ALTER TABLE prediction MODIFY COLUMN pe VARCHAR(3) NULL;
ALTER TABLE prediction MODIFY COLUMN ane VARCHAR(3) NULL;
ALTER TABLE prediction MODIFY COLUMN sg NUMERIC(5,3) NULL;
ALTER TABLE prediction MODIFY COLUMN al INTEGER NULL;
ALTER TABLE prediction MODIFY COLUMN su INTEGER NULL;
ALTER TABLE prediction MODIFY COLUMN rbc VARCHAR(8) NULL;
ALTER TABLE prediction MODIFY COLUMN pc VARCHAR(8) NULL;
ALTER TABLE prediction MODIFY COLUMN pcc VARCHAR(11) NULL;
ALTER TABLE prediction MODIFY COLUMN ba VARCHAR(11) NULL;
ALTER TABLE prediction MODIFY COLUMN bgr NUMERIC(10,2) NULL;
ALTER TABLE prediction MODIFY COLUMN bu NUMERIC(10,2) NULL;
ALTER TABLE prediction MODIFY COLUMN sc NUMERIC(10,2) NULL;
ALTER TABLE prediction MODIFY COLUMN sod NUMERIC(10,2) NULL;
ALTER TABLE prediction MODIFY COLUMN pot NUMERIC(10,2) NULL;
ALTER TABLE prediction MODIFY COLUMN hemo NUMERIC(10,2) NULL;
ALTER TABLE prediction MODIFY COLUMN pcv NUMERIC(10,2) NULL;
ALTER TABLE prediction MODIFY COLUMN wc NUMERIC(12,2) NULL;
ALTER TABLE prediction MODIFY COLUMN rc NUMERIC(10,2) NULL;
