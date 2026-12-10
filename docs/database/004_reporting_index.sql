-- Vremenski opseg poslednjih 30 dana bez filtera po statusu.
-- Postojeći indeks (status, submitted_at) nije zamena za vodeću vremensku kolonu.
-- Nema izmene podataka ili novih tabela. Ponovljivo izvršavanje.
BEGIN;
CREATE INDEX IF NOT EXISTS idx_requests_submitted ON access_requests(submitted_at);
COMMIT;
