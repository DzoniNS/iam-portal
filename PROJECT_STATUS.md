# IAM Portal — status projekta

## Završeno pre tekuće faze
- Java 21 / Spring Boot 4.2.0 / PostgreSQL 19, paket rs.metropolitan.iam.
- Sedam tabela, šest entiteta i šest repozitorijuma; SQL u docs/database/schema.sql.
- Autentifikacija iz baze, BCrypt, CSRF, POST odjava i osnovni RBAC.
- Login, Dashboard i 403 stranica; opciona dev inicijalizacija pet korisnika.
- Prethodna provera: 71 uspešan test.

## Git istorija
- b567456 — Initialize IAM Portal Spring Boot project
- 52fba9c — Add IAM data model, repositories and PostgreSQL integration tests
- 3951f4a — Implement database authentication and password security
- 2d9947c — Add role-based authorization and security tests

## Tekuća faza
Grana feature/user-resource-management: administracija korisnika, katalog,
transakcijski audit, izolovani PostgreSQL testovi i trajna dokumentacija.
Administracija korisnika je implementirana: DTO forme, pretraga/filteri, uloge, rukovodioci, aktivacija/deaktivacija i BCrypt reset. Zaštite samoadministracije, poslednjeg administratora i ciklusa su proverene i konkurentnim testovima. Audit podrška je transakcijska. Izolovani clean verify: 86 uspešnih testova, sedam tabela. Slede katalog i završna audit dokumentacija.

## Poznata ograničenja i sledeći zadaci
- Workflow zahteva i provere vlasništva/podređenosti još nisu implementirani.
- Nema produkcionih integracija, 2FA, resetovanja lozinke e-mailom niti rate limiting-a.
- Promene statusa/uloga ne brišu postojeće sesije.
- Nakon administracije slede servisi za zahteve, odobravanje i realizaciju,
  zatim audit pregled, statistika i proširen UI.
