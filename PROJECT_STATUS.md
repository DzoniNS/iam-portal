# IAM Portal — status projekta

Ažurirano: 10. decembar 2026. Završena faza kompletnog workflow-a zahteva za pristup.
Java 21, Spring Boot 4.2.0, PostgreSQL 19; modularni monolit sa tri sloja, paket rs.metropolitan.iam.
Komunikacija, dokumentacija i korisnički interfejs su na srpskom jeziku, latinicom, u UTF-8.

## Implementirano
- Sedam tabela, šest JPA entiteta, repozitorijumi i dokumentovan SQL model.
- Autentifikacija iz baze, BCrypt 12, CSRF, POST odjava i HTTP/metodska autorizacija.
- Administracija korisnika: pretraga, filteri, kreiranje/izmena, uloge, rukovodilac,
  aktivacija/deaktivacija i reset lozinke. Zaštite od ciklusa, samodeaktivacije,
  uklanjanja sopstvene administratorske uloge i gubitka poslednjeg administratora.
- Katalog aktivnih resursa i administratorsko upravljanje bez fizičkog brisanja.
- RequestService, DTO-i, kontroler i stranice za novi zahtev, sopstvene zahteve,
  zahteve podređenih, sve zahteve, realizaciju, detalje i dodeljena prava.
- Podnosilac iz sesije; aktivan resurs, aktivan neposredni MANAGER i obavezno
  obrazloženje. Blokirani dupli aktivni zahtevi i zahtev za već dodeljen pristup.
- MANAGER odlučuje o neposredno podređenima; IT_SECURITY o svim tuđim zahtevima.
  Niko ne odlučuje o sopstvenom zahtevu, ni sa više uloga. Odbijanje zahteva razlog.
- Podnosilac povlači SUBMITTED ili APPROVED zahtev u REVOKED, pre realizacije,
  bez brisanja istorije odluke. REJECTED/REVOKED dozvoljavaju novi zahtev.
- IAM_ADMIN realizuje samo APPROVED zahtev za aktivnog korisnika i resurs;
  jedan AccessGrant, administrator, vreme i COMPLETED status u istoj transakciji.
- IAM_ADMIN, IT_SECURITY i AUDITOR pregledaju sve zahteve uz pretragu i status.
  AUDITOR nema pravo izmene tuđih zahteva samo na osnovu te uloge.
- Audit promena korisnika/resursa i svih koraka workflow-a, uključujući povlačenje;
  poslovna promena i audit u istoj transakciji, bez lozinki i hash vrednosti.
- Trenutna ovlašćenja, vlasništvo i podređenost proveravaju se u servisima iz baze.
- Opcioni dev podaci: pet fiktivnih korisnika i pet simuliranih resursa.
  Novi Nikola i Stefan dobijaju Bojana kao rukovodioca; postojeći odnosi se ne menjaju.

## Rezultati provera
- Prethodne faze: model 28, autentifikacija/RBAC 71, administracija 95, prevodi 97 testova.
- Workflow etapa 1: 104; etapa 2: 114; završni **clean verify: 127 uspešnih testova,
  0 neuspeha, 0 grešaka, 0 preskočenih; BUILD SUCCESS**.
- Novi testovi proveravaju realne servise/HTTP prikaze, vlasništvo, važeće uloge,
  hijerarhiju, status, duplikate, CSRF, audit i rollback pri neuspehu audita.
- Paralelni pokušaji podnošenja, odlučivanja i realizacije, kao i sukobi sa povlačenjem,
  potvrđuju konzistentne statuse i najviše jedan grant. Postojeći @Version test prolazi.
- Izolovani klaster 127.0.0.1:55432/iam_test, prinudna test konfiguracija,
  bez demo inicijalizacije. Testni klaster zaustavljen nakon provera.
- Potvrđeno sedam tabela u izolovanoj bazi, u dokumentovanoj SQL šemi i u iam_db.
- Migracija 003 proverena ponovljenim izvršavanjem nad testnim postojećim podacima.
- Migracija 003 primenjena u lokalnoj iam_db. Upoređeni otisci redova svih sedam tabela
  pre/posle: postojeći podaci nepromenjeni. Baza ima 5 korisnika, 0 resursa i 0 zahteva.
- Aplikacija na portu 8080 nije restartovana; za nove funkcionalnosti pokrenuti novu verziju.

## Model baze
Tačno sedam tabela: users, roles, user_roles, resources, access_requests, access_grants, audit_logs.
Dodate su samo decision_note varchar(2000) i revoked_at timestamp with time zone u access_requests.
Prošireni su CHECK uslovi za REVOKED i audit akciju REQUEST_REVOKED. Nema novih tabela.
Zadržani su @Version i UNIQUE(request_id). Duplikate korisnik–resurs sprečava servis pod
zajedničkim PostgreSQL transakcijskim zaključavanjem. SQL: docs/database/schema.sql i migracija 003.

## Git istorija
| Commit | Promena |
|---|---|
| b567456 | Initialize IAM Portal Spring Boot project |
| 52fba9c | Add IAM data model, repositories and PostgreSQL integration tests |
| 3951f4a | Implement database authentication and password security |
| 2d9947c | Add role-based authorization and security tests |
| 9c6bf37 | Implement user administration and validation |
| a528085 | Implement resource catalog management and audit logging |
| 878d5ec | Localize interface and documentation in Serbian Latin |
| 586ae91 | Implement access request submission and ownership validation |
| a4b4799 | Implement manager approval and rejection workflow |
| Završni commit ove faze | Implement access fulfillment and workflow integration tests |

Poslednji red označava commit koji sadrži ovu verziju dokumenta; ID daje
`git log -1 --oneline feature/access-request-workflow`. Faza se isporučuje spajanjem
feature/access-request-workflow u develop nakon uspešnih provera. Bez GitHub objavljivanja.
Ukupno deset smislenih razvojnih commit-a nakon ove faze.

## Datoteke ove faze
Java putanje su relativne u odnosu na src/main/java/rs/metropolitan/iam.

Nove datoteke:
- access/dto/RequestForm.java, RequestView.java, GrantView.java.
- access/service/RequestService.java; access/web/RequestController.java.
- src/main/resources/templates/requests/form.html, list.html, details.html, grants.html.
- src/test/java/rs/metropolitan/iam/access/WorkflowIntegrationTest.java.
- docs/workflow.adoc; docs/database/003_access_request_workflow.sql.

Izmenjene datoteke:
- access/model/AccessRequest.java, RequestStatus.java;
  access/repository/AccessRequestRepository.java, AccessGrantRepository.java.
- audit/model/AuditAction.java; audit/service/AuditService.java.
- security/SecurityConfig.java; security/authorization/CanDecideRequests.java,
  CanAdminister.java, CanUseOwnRequests.java; web/OperationExceptionHandler.java.
- config/DemoDataInitializer.java.
- src/main/resources/messages.properties; templates/dashboard.html, resources/list.html.
- Testovi: AccessRequestTest, RbacIntegrationTest, DemoDataInitializerTest.
- AGENTS.md, PROJECT_STATUS.md, docs/security.adoc, docs/database/schema.sql.

## HTTP rute i demonstracija
| Metod/ruta | Namena |
|---|---|
| GET /resources | Katalog aktivnih resursa i veza Zatraži pristup |
| GET /requests/new; POST /requests | Forma i podnošenje |
| GET /requests/mine | Sopstveni zahtevi, pretraga/status/stranice |
| GET /requests/{id} | Detalji uz proveru prava pristupa |
| GET /manager/requests | Zahtevi neposredno podređenih |
| GET /requests/all | Svi zahtevi za IAM_ADMIN, IT_SECURITY, AUDITOR |
| POST /requests/{id}/approve; /reject | Odluka MANAGER ili IT_SECURITY, bez sopstvenih odluka |
| POST /requests/{id}/revoke | Povlačenje sopstvenog zahteva pre realizacije |
| GET /admin/requests | Odobreni zahtevi za realizaciju |
| POST /requests/{id}/complete | Realizacija za IAM_ADMIN |
| GET /admin/grants | Evidencija dodeljenih prava za IAM_ADMIN |

Sve mutacije zahtevaju CSRF token. /login i /dashboard ostaju početne stranice.
Administracija je na /admin/users i /admin/resources.
Za demonstraciju: uključiti opcioni dev profil, kao Nikola dodeliti Stefanu Bojana
kroz postojeću formu korisnika, kao Stefan podneti zahtev, kao Bojan ili Filip odobriti,
a kao Nikola realizovati. Milan proverava prikaz svih zahteva bez mogućnosti izmene.
Detaljna uputstva, odbijanje, povlačenje, promenljive okruženja i migracije: docs/workflow.adoc i docs/security.adoc.

## Poznata ograničenja i sledeći zadaci
- Realizacija je simulacija; nema spoljnih integracija ni ukidanja već dodeljenih prava.
- Nema dvostepenog odobravanja: dovoljna je odluka nadležnog rukovodioca ili IT bezbednosti.
- Nema kompletnog prikaza audit istorije, statistike, 2FA, ograničenja učestalosti
  prijava niti samostalnog resetovanja lozinke.
- Sesije se ne poništavaju globalno; servisi proveravaju trenutno stanje baze.
  Nova prijava može biti potrebna za tek dodeljenu ulogu; početna stranica koristi uloge iz sesije.
- Zajednička zaključavanja daju jednostavnu zaštitu, ali serijalizuju upise i ograničavaju propusnost.
- Direktni SQL može zaobići servisna pravila; nema okidača za poslovni workflow.
- Već odobrene odluke ostaju istorijske i posle promene rukovodioca.
- Stare administratorske forme nemaju optimističku zaštitu običnih izmena; zahtevi imaju @Version.
- Sledeća faza: pregled audit istorije, statistika i dopuna dokumentacije za odbranu.

Ažurirati ovaj dokument nakon svake završene razvojne faze.

## Audit i statistika — etapa 1
Audit istorija je implementirana na /audit, sa serverskom paginacijom, filterima,
sortiranjem i proverom trenutnih ovlašćenja. Detalji izlaze samo kroz bezbedan DTO.
Izolovani clean verify: 133 uspešna testa, sedam tabela. Dokumentacija: docs/reporting.adoc.
Grana: feature/audit-statistics. Statistika i novi Dashboard slede u drugoj etapi.
