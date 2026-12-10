-- Workflow: obrazloženje odluke i vreme povlačenja; bez novih tabela.
-- Pokrenuti nad postojećom šemom pre pokretanja nove verzije aplikacije.
-- Stari podaci ostaju netaknuti; istorijske odluke mogu imati praznu napomenu.
-- Ponovljeno izvršavanje je dozvoljeno. Sve promene su u jednoj transakciji.
BEGIN;
ALTER TABLE access_requests ADD COLUMN IF NOT EXISTS decision_note varchar(2000);
ALTER TABLE access_requests ADD COLUMN IF NOT EXISTS revoked_at timestamp(6) with time zone;
ALTER TABLE access_requests DROP CONSTRAINT IF EXISTS access_requests_status_check;
ALTER TABLE access_requests ADD CONSTRAINT access_requests_status_check
    CHECK (status IN ('SUBMITTED', 'APPROVED', 'REJECTED', 'COMPLETED', 'REVOKED'));
ALTER TABLE access_requests DROP CONSTRAINT IF EXISTS ck_requests_state;
ALTER TABLE access_requests ADD CONSTRAINT ck_requests_state CHECK (
    length(trim(justification)) > 0 AND (
        (status = 'SUBMITTED' AND decided_by_id IS NULL AND decided_at IS NULL AND revoked_at IS NULL)
        OR (status IN ('APPROVED', 'REJECTED', 'COMPLETED')
            AND decided_by_id IS NOT NULL AND decided_at IS NOT NULL AND revoked_at IS NULL)
        OR (status = 'REVOKED' AND revoked_at IS NOT NULL AND
            ((decided_by_id IS NULL AND decided_at IS NULL) OR
             (decided_by_id IS NOT NULL AND decided_at IS NOT NULL)))
    )
);
ALTER TABLE audit_logs DROP CONSTRAINT IF EXISTS audit_logs_action_check;
ALTER TABLE audit_logs ADD CONSTRAINT audit_logs_action_check CHECK (action IN (
    'USER_CREATED', 'USER_UPDATED', 'USER_ACTIVATED', 'USER_DEACTIVATED',
    'ROLE_ASSIGNED', 'ROLE_REMOVED', 'MANAGER_ASSIGNED', 'PASSWORD_RESET',
    'RESOURCE_CREATED', 'RESOURCE_UPDATED', 'RESOURCE_ACTIVATED', 'RESOURCE_DEACTIVATED',
    'REQUEST_SUBMITTED', 'REQUEST_APPROVED', 'REQUEST_REJECTED', 'REQUEST_REVOKED', 'ACCESS_GRANTED'
));
COMMIT;
