# IAM Portal — status projekta

Ažurirano: 18. decembar 2026. Završna priprema demonstracije i nezavisnog pregleda.
Java 21, Spring Boot 4.2.0, PostgreSQL 19; modularni monolit sa tri sloja, paket rs.metropolitan.iam.
Komunikacija, dokumentacija i korisnički interfejs su na srpskom jeziku, latinicom, u UTF-8.

## Završna priprema — aktuelno stanje
- Korisnik je primenio SQL 005/006. Read-only proverom potvrđeni su security_version,
  iam_owner vlasništvo nad bazom, public šemom i sedam tabela, NOLOGIN vlasnik,
  ograničeni iam_user, audit SELECT/INSERT bez UPDATE/DELETE/TRUNCATE.
  Aktivne JDBC konekcije koriste iam_user; glavna login stranica vraća HTTP 200.
  Migracije nisu ponovo izvršavane na glavnoj bazi i poslovni podaci nisu menjani.
- ShowcaseInitializer: eksplicitni IAM_SHOWCASE_ENABLED=true i dev profil,
  dodatna provera imena zasebne baze iam_showcase; odbijanje neprazne nepoznate baze.
  Jedna transakcija i advisory zaključavanja, marker za ponovljivost; bez resetovanja
  korisnika, lozinki ili istorije. Interfejs označava sintetičku demonstraciju.
- Ciljni početni skup: 15 korisnika, 5 uloga, 10 resursa, 30 zahteva
  (SUBMITTED 6, APPROVED 5, COMPLETED 12, REJECTED 4, REVOKED 3), 12 pristupa,
  91 audit događaj. Datumi pokrivaju 30 UTC dana. Stefan ima slobodne resurse 4–10.
- scripts/start-showcase.ps1 provereno instalira aktuelnu schema.sql i SQL 006
  na praznom odvojenom klasteru, zatim pokreće aplikaciju uz validate i iam_user.
  Primarni showcase: 127.0.0.1:8081, baza 55433. Posebna kopija na 8082/55434
  služi browser proverama, da osnovni skup ne bude promenjen.
- **clean verify: 161 test, 0 neuspeha, 0 grešaka, 0 preskočenih; BUILD SUCCESS.**
  Šest novih testova proverava fixture, poslovne odnose, ponovljivost, očuvanje
  lozinke, zabranu glavne/neprazne baze, validaciju lozinke i rollback.
- JaCoCo: linije 874/905 (96,57%), grane 415/470 (88,30%), metode 321/336 (95,54%),
  klase 58/59 (98,31%). Nema isključenja, prag 80% je zadovoljen.
- Posle zaustavljanja IAM aplikacije završni clean verify izvršen je iz korena projekta na izolovanoj iam_test bazi. Portovi 8080–8082 su slobodni, a glavni PostgreSQL ostaje uključen.
- Nova dokumentacija: README.md, docs/demo-scenario.md, uputstvo za migracionu
  skriptu i završni snimci u docs/screenshots/final. Migraciona skripta iz prethodnog
  koraka uključena je u završnu isporuku. Postojeće migracije nisu menjane po smislu;
  SQL 006 sada dozvoljava i ime izolovane baze iam_showcase.
- Stvarni Chromium: uspešne prijave/odjave svih pet uloga; Stefan podnosi tri
  zahteva, Bojan odobrava, Nikola realizuje, Filip odbija, Stefan povlači;
  Milan pregleda audit/statistiku i dobija zabranu pristupa administraciji.
  Verifikaciona kopija ima 33 zahteva/13 pristupa nakon scenarija; trajni skup
  ostaje 30/12. Sačuvano svih 18 PNG snimaka (17 desktop 1920×1080, jedan 390×844).
- Izvorni kod i resursi testirane kopije upoređeni SHA-256 otiscima sa radnim
  stablom: bez razlika. Arhiva se pravi skriptom scripts/create-review-archive.ps1,
  bez .git/.idea, dumpova, lozinki, lokalnih konfiguracija ili nepotrebnih binarnih
  datoteka. JUnit XML u arhivi ne sadrži JVM properties ni runtime stdout/stderr;
  rezultati testova su očuvani. Pregled Git istorije nema imena autora ili e-mailove.
- Nema GitHub objavljivanja niti prepisivanja Git istorije. Završni commit treba
  posmatrati kao petnaesti razvojni commit, sa funkcionalno povezanim završnim materijalima.

Sledeći odeljci čuvaju rezultate prethodnih faza; njihove tadašnje napomene o
neprimenjenim migracijama zamenjene su potvrdom iz ovog odeljka.

## Bezbednosna revizija i kvalitet
- Opoziv sesija preko users.security_version: promena statusa, lozinke, uloga ili
  korisničkog imena poništava staru sesiju pri sledećem zahtevu. Filter radi pre HTTP
  autorizacije; CurrentUser proverava verziju i unutar poslovnih servisa.
- Zadržani BCrypt 12, CSRF i POST odjava; eksplicitni session fixation, cookie-only
  sesije, HttpOnly, SameSite=Lax, timeout 30 minuta, CSP i no-referrer.
- Podrazumevani ddl-auto=validate, SQL ispis isključen, greške bez tehničkih detalja.
- ResourceService zaključava korisničko pa resursno stanje radi konkurentnog opoziva
  administratorske uloge. Dodate granice paginacije i validacija ID-jeva forme.
- Tomcat 11.0.27 → 11.0.30 prema zvaničnim bezbednosnim objavama; Boot ostaje 4.2.0.
- SQL 005 dodaje jedinu novu kolonu security_version. SQL 006 prenosi vlasništvo
  na NOLOGIN iam_owner i ograničava iam_user, posebno audit na SELECT/INSERT.
  Oba postupka su proverena u izolovanoj bazi. NISU primenjena na glavnu iam_db.
  Nova verzija zahteva 005 pre pokretanja; 006 izvršava PostgreSQL administrator.
- **clean verify: 155 testova, 0 neuspeha, 0 grešaka, 0 preskočenih; BUILD SUCCESS.**
- JaCoCo bez isključenja: linije 819/848 (96,58%), grane 358/410 (87,32%),
  metode 318/331 (96,07%), klase 57/57 (100%). Maven verify zahteva 80% linija.
  HTML: target/site/jacoco/index.html; XML: target/site/jacoco/jacoco.xml.
- Privremena funkcionalna matrica: 48/48 zahteva ima povezanu uspešnu automatizovanu
  proveru. Zvanična fakultetska lista nije dostupna; ovo nije procenat iscrpljenih scenarija.
- Stvarni Chromium workflow: Stefan podnosi, Bojan odobrava, Nikola realizuje,
  Filip odbija drugi zahtev, Milan čita bez administracije, Stefan povlači treći.
  Aplikacija je koristila ograničen SQL nalog u iam_test, uz potvrđene HttpOnly/Lax kolačiće.
- Potvrđeno sedam tabela. Testna aplikacija i server su zaustavljeni. Glavna baza,
  lozinke i demo podaci nisu menjani; isti brojevi redova i otisci svih sedam tabela
  potvrđeni su pre/posle. Glavna aplikacija nije restartovana.
- Git provera nije našla tajne po proveravanim obrascima/poznatim IAM vrednostima;
  istorija sadrži ličnu e-mail adresu autora. Istorija nije prepisivana, nema GitHub objave.
- Novi fajlovi: security/SessionValidityFilter.java, security/AuditDatabaseProtectionTest.java,
  docs/database/005_session_security_version.sql, 006_application_privileges.sql,
  docs/security-review.adoc, docs/test-results.md i docs/requirements-traceability.md.
  Izmene su u User/PortalUserDetails/CurrentUser, sigurnosnoj konfiguraciji, validaciji,
  servisnim zaključavanjima, Maven-u, postojećim testovima, login poruci i dokumentaciji.
- Detaljni nalazi, SQL uputstva i ograničenja: docs/security-review.adoc.
  Procenti po modulima: docs/test-results.md. Matrica: docs/requirements-traceability.md.

## Prethodna faza: vizuelno unapređenje interfejsa
- Tamnoplava bočna navigacija, svetla radna površina, bele kartice i pregledne tabele.
- Zajednički Thymeleaf raspored, zaglavlje, korisnički profil, navigacija prema ulogama,
  aktivna stavka, poruke, statusi, ikonice i paginacija.
- Usklađeni login, Dashboard, korisnici, resursi, zahtevi, audit, statistika i greške.
- Responsive prikaz, lokalni CSS/SVG/JavaScript, vidljiv fokus i potvrde osetljivih radnji.
- Novi fajlovi: UiModelAdvice.java, templates/layout/shell.html i components.html,
  static/js/portal.js, static/favicon.svg, docs/ui.adoc i osam snimaka u docs/screenshots.
- Izmenjeni portal.css, postojeći HTML šabloni, SecurityConfig (GET lokalnih resursa)
  i ReportingIntegrationTest. Poslovni servisi, HTTP poslovne rute i model baze nisu menjani.
- **clean verify: 143 testa, 0 neuspeha, 0 grešaka, 0 preskočenih; BUILD SUCCESS.**
  Potvrđeno sedam tabela u izolovanoj iam_test bazi na portu 55432.
- Stvarni Chromium pregled na portu 8081: desktop i viewport 390 × 844, prazni prikazi,
  forme, potvrda/odustajanje, podnošenje zahteva, audit i dinamička statistika.
  Automatizovane provere obuhvataju sve uloge; browser sesija je administratorska.
- Glavna baza i aplikacija na portu 8080 nisu menjane. Nema migracije baze.
- Detalji komponenti, snimci, ručne provere i ograničenja: docs/ui.adoc.

## Implementirano u fazi audit/statistika
- AuditService/AuditLogRepository: pretraga izvršioca i predmeta, filteri aktivnosti,
  tipa/ID-ja predmeta i UTC perioda, redosled vreme/ID opadajuće, stranice po 20 redova.
- Audit prikaz je isključivo za čitanje. DTO ne otkriva proizvoljne detalje ili tajne;
  prikazuje samo poznatu strukturiranu ulogu za dodelu/uklanjanje uloge.
- StatisticsService/StatisticsRepository: agregacije korisnika, resursa, pet statusa,
  pristupa, pet najtraženijih resursa, 30 UTC dana i deset poslednjih audit aktivnosti.
- DashboardService: sopstveni brojači i pet zahteva za svakog aktivnog korisnika;
  panel podređenih za MANAGER; globalni panel za IAM_ADMIN, IT_SECURITY, AUDITOR;
  odobreni zahtevi za administratora i tuđi zahtevi za odluku IT bezbednosti.
- Višestruke uloge kombinuju panele bez dupliranja. Trenutna ovlašćenja i aktivan
  status proveravaju se u bazi i u servisima, ne samo preko prikaza dugmadi.
- HTML/CSS grafikoni i kartice, bez nove JavaScript biblioteke. Bez promena workflow pravila.

## Ranije implementirano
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

## Rezultati prethodne faze audit/statistika
- Audit etapa: 133 uspešna testa. Završni **clean verify: 141 test, 0 neuspeha,
  0 grešaka, 0 preskočenih; BUILD SUCCESS**.
- Testovi proveravaju HTTP i servise, sve uloge, stare sesije, kombinovane uloge,
  filtriranje/paginaciju, tačne agregate, pet statusa, UTC granice, prazne rezultate,
  izolaciju tuđih zahteva i pretragu stvarnog REQUEST_REVOKED događaja.
- Testovi su izvršeni isključivo na 127.0.0.1:55432/iam_test. Testni server je zaustavljen.
- Sedam tabela potvrđeno i u testnoj i u glavnoj bazi. Migracija 004 dodaje samo
  idx_requests_submitted; primenjena je u iam_db. Otisci svih redova pre i posle su isti.
- Na kraju prethodne faze iam_db je imala 5 korisnika, 0 resursa, 0 zahteva i 0 audit zapisa; prikazi će
  zato imati nule dok korisnik ne pokrene opcioni demo profil i izvrši workflow.
- Postojeći korisnički odnosi i lozinke nisu menjani. Aplikacija nije restartovana.

## Prethodne provere workflow-a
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
Aktuelna revizija dodaje security_version u users; SQL 005 i 006 se ručno primenjuju u glavnoj bazi. Sedam tabela ostaje nepromenjeno po broju.

Prethodna faza izveštavanja dodala je indeks idx_requests_submitted(submitted_at), zbog opsega
30 dana nezavisno od statusa. Nema novih tabela ni kolona; detalji su u docs/reporting.adoc.

Promene prethodne workflow faze:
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
| b07974f | Implement access fulfillment and workflow integration tests |
| af56ba0 | Implement searchable audit history and access controls |
| b4751df | Add role-based dashboard and system statistics |
| 3e21bd5 | Refine enterprise IAM portal interface and reusable UI components |
| af27108 | Harden IAM security and add comprehensive test coverage |
| Završni commit dokumentovan ovom verzijom | Prepare isolated showcase and final project review package |

Poslednji red označava commit koji sadrži ovu verziju dokumenta; ID daje
`git log -1 --oneline feature/final-showcase`. Faza se isporučuje spajanjem
feature/final-showcase u develop nakon uspešnih provera. Bez GitHub objavljivanja.
Ukupno petnaest smislenih razvojnih commit-a nakon ove faze.

## Datoteke faze audit/statistika
Nove datoteke (Java putanje od src/main/java/rs/metropolitan/iam):
- audit/dto/AuditFilter.java, AuditView.java; audit/web/AuditController.java.
- reporting/dto/StatisticsView.java, DashboardView.java;
  reporting/repository/StatisticsRepository.java;
  reporting/service/StatisticsService.java, DashboardService.java;
  reporting/web/ReportingController.java; config/TimeConfig.java.
- templates/audit/list.html, table.html; templates/reporting/fragments.html;
  templates/statistics.html (u src/main/resources).
- Testovi reporting/AuditFilterTest.java i ReportingIntegrationTest.java.
- docs/reporting.adoc i docs/database/004_reporting_index.sql.

Izmenjeno: audit/service/AuditService.java, audit/repository/AuditLogRepository.java,
security/CurrentUser.java, web/PageController.java, access/model/AccessRequest.java;
messages.properties, templates/dashboard.html i static/css/portal.css;
AGENTS.md, PROJECT_STATUS.md, docs/database/schema.sql, docs/security.adoc,
docs/workflow.adoc, docs/administration.adoc. Postojeće HTTP zaštite /audit i /statistics
već su odgovarale traženim ulogama i ostale su na snazi.

## Datoteke prethodne workflow faze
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

## Nove HTTP rute i provera
- GET /audit: audit pretraga/filteri i paginacija za IAM_ADMIN, IT_SECURITY i AUDITOR.
- GET /statistics: globalni pokazatelji i grafikoni za iste tri uloge.
- GET /dashboard: kombinovani paneli prema trenutnim ulogama aktivnog korisnika.
- POST/PUT/PATCH/DELETE na /audit i /statistics nisu dozvoljeni, ni administratoru.
- Za ručnu proveru pokrenuti novu verziju aplikacije. Nikola, Filip i Milan mogu
  otvoriti globalne prikaze; Stefan i Bojan bez dodatne uloge dobijaju zabranu.
- Detaljni filteri, definicije agregacija, namena indeksa, podaci za demonstraciju
  i ograničenja opisani su u docs/reporting.adoc.

## HTTP rute workflow-a i demonstracija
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
- Nema 2FA, ograničenja učestalosti prijava niti samostalnog resetovanja lozinke.
- Stare sesije se odbijaju pri sledećem zahtevu preko verzije u bazi; već započet read-only odgovor ne može se retroaktivno povući. Za više instanci ostaje organizovanje HTTP sesija i HTTPS/proxy podešavanja.
- Zajednička zaključavanja daju jednostavnu zaštitu, ali serijalizuju upise i ograničavaju propusnost.
- Direktni SQL može zaobići servisna pravila; nema okidača za poslovni workflow.
- Već odobrene odluke ostaju istorijske i posle promene rukovodioca.
- Stare administratorske forme nemaju optimističku zaštitu običnih izmena; zahtevi imaju @Version.
- Audit details prikazuje samo poznat strukturirani format, ne proizvoljan slobodan tekst.
- Izvršilac se prikazuje sa trenutnim korisničkim imenom; nema istorije starih imena.
- Nema izvoza ni automatskog osvežavanja izveštaja; dnevni grafikon prikazuje fiksnih 30 UTC dana.
- Vizuelna provera obavljena je u Chromium-u; nisu provereni svi pregledači niti sprovedena potpuna WCAG revizija.
- Sledeći zadatak: administratorska primena SQL 005 i 006, završna demonstracija i usklađivanje privremene matrice sa zvaničnim fakultetskim zahtevima.

Ažurirati ovaj dokument nakon svake završene razvojne faze.

## Priprema primene migracija — 18.12.2026.
- Provereno: u glavnoj `iam_db` nedostaje `users.security_version`; svih sedam
  tabela poseduje `iam_user`, koji još ima UPDATE i DELETE pravo nad audit zapisima.
- IAM nije bio pokrenut; PostgreSQL na portu 5432 ostavljen je uključen.
- Napravljen je Custom backup izvan repozitorijuma:
  `C:\IAM-Backup\iam_db_before_005_006_20261218_111309.dump` (22.724 bajta).
  `pg_restore --list` uspešno je pročitao katalog arhive (74 reda izlaza).
- Postojeća konfiguracija nije omogućila administratorsku prijavu bez unosa
  lozinke. Migracije nisu primenjene i glavna baza nije izmenjena.
- Dodata je `scripts/apply-main-migrations.ps1` za interaktivni administratorski
  unos, novi backup, primenu 005/006, proveru integriteta/privilegija i pokretanje
  aplikacije. Uputstvo: `docs/database/apply-main-migrations.md`.
- PowerShell parser nije prijavio sintaksne greške. Skripta nije u celosti
  izvršena; pokretanje aplikacije i HTTP provera čekaju uspešne migracije.
- Nisu pokretani novi Maven testovi niti pravljen novi Git commit.
