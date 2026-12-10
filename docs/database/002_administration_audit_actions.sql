-- Proširenje audit akcija bez promene tabela ili postojećih redova.
-- Izvršiti pre upotrebe administrativnih servisa nad postojećom šemom.
-- Ponovljeno izvršavanje je dozvoljeno; sve prethodne akcije ostaju podržane.
BEGIN;
ALTER TABLE audit_logs DROP CONSTRAINT IF EXISTS audit_logs_action_check;
ALTER TABLE audit_logs ADD CONSTRAINT audit_logs_action_check CHECK (action IN (
    'USER_CREATED', 'USER_UPDATED', 'USER_ACTIVATED', 'USER_DEACTIVATED',
    'ROLE_ASSIGNED', 'ROLE_REMOVED', 'MANAGER_ASSIGNED', 'PASSWORD_RESET',
    'RESOURCE_CREATED', 'RESOURCE_UPDATED', 'RESOURCE_ACTIVATED', 'RESOURCE_DEACTIVATED',
    'REQUEST_SUBMITTED', 'REQUEST_APPROVED', 'REQUEST_REJECTED', 'ACCESS_GRANTED'
));
COMMIT;
