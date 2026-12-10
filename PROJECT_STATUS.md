# IAM Portal — status projekta

Ažurirano: 10. decembar 2026. Završena faza usklađivanja jezika korisničkog interfejsa i dokumentacije.
Java 21, Spring Boot 4.2.0, PostgreSQL 19; modularni monolit, rs.metropolitan.iam.

## Implementirano
- Sedam tabela, šest JPA entiteta/repozitorijuma i dokumentovan SQL model.
- PostgreSQL autentifikacija, BCrypt 12, CSRF, POST odjava, HTTP i metodski RBAC.
- Prijava, početna stranica sa navigacijom prema ulogama i prikaz greške 403.
- UserService, DTO-i i forme: paginirana pretraga, filteri statusa/uloge,
  kreiranje/izmena, uloge, rukovodilac, aktivacija/deaktivacija i reset lozinke.
- Jedinstveni username/email, obavezna polja, zaštita od sopstvenog rukovodioca,
  ciklusa, samodeaktivacije, uklanjanja sopstvene IAM_ADMIN uloge i gubitka poslednjeg administratora.
- ResourceService: aktivni katalog za aktivne prijavljene korisnike;
  IAM_ADMIN administracija, pretraga, filteri, izmena i promena statusa.
- Nema fizičkog brisanja korisnika/resursa; istorijske veze ostaju.
- AuditService: poslovna promena i audit u istoj transakciji, bez tajni.
- Novi servisi proveravaju aktuelni status i uloge iz baze i pri staroj sesiji.
- Opciona, ponovljiva dev inicijalizacija pet korisnika i pet simuliranih resursa.

## Rezultati provera
- Prethodna faza: 71 uspešan test; administracija korisnika: 86 testova.
- Administracija korisnika i resursa: 95 uspešnih testova.
- Završni izolovani clean verify posle prevoda: **97 testova, 0 grešaka, 0 preskočenih; BUILD SUCCESS**.
- Raspodela: model 27 + contextLoads 1, autentifikacija 12, RBAC 23,
  demo korisnici 8, demo resursi 2, administracija i jezički prikazi 22, validacija 2.
- Provereni konkurentni upisi, ciklusi, poslednji administrator, rollback pri
  neuspehu audita, stvarni Thymeleaf prikazi, CSRF i servisna autorizacija.
- Zasebni PostgreSQL klaster: 127.0.0.1:55432/iam_test. DynamicPropertySource
  sprečava preusmeravanje testova na demo bazu preko Windows promenljivih.
- Test klaster je zaustavljen po završetku; potvrđeno tačno sedam tabela.
- U prethodnoj fazi u iam_db primenjena je samo DDL izmena audit CHECK ograničenja; demonstracioni
  redovi ostali nepromenjeni: 5 korisnika, 0 resursa, 0 audit zapisa.
- Ranije pokrenuta aplikacija nije restartovana u ovoj fazi. Za ručnu proveru
  restartovati spring-boot:run ili koristiti novi JAR.

## Git istorija
| Commit | Promena |
|---|---|
| b567456 | Initialize IAM Portal Spring Boot project |
| 52fba9c | Add IAM data model, repositories and PostgreSQL integration tests |
| 3951f4a | Implement database authentication and password security |
| 2d9947c | Add role-based authorization and security tests |
| 9c6bf37 | Implement user administration and validation |
| a528085 | Implement resource catalog management and audit logging |
| Završni commit ove faze | Localize interface and documentation in Serbian Latin |

Poslednji red je commit koji sadrži ovu verziju dokumenta; njegov ID daje
`git log --oneline feature/serbian-localization`.
Isporuka ove faze: develop, spajanjem feature/serbian-localization nakon uspešnih provera. Bez GitHub objavljivanja.

## Jezičko usklađivanje
- AGENTS.md sadrži trajna pravila za srpski jezik, latinicu i UTF-8.
- Šabloni koriste srpsku latinicu; uloge i statusi imaju prevedene prikaze,
  dok interne vrednosti, tehnički identifikatori i Git poruke ostaju na engleskom.
- Dodati messages.properties, ValidationMessages.properties i templates/error.html.
- Prevedene poruke validacije, korisničke poruke i komentari SQL dokumentacije.
- Provereni prikazi uloga, statusa i validacije i sa engleskim jezikom pregledača,
  kao i HTML stranica greške bez otkrivanja tehničke poruke.
- U pregledanim projektnim datotekama nisu pronađeni poljski tekstovi.
- Poslovna logika, SQL naredbe i struktura sedam tabela nisu menjani.
  Testovi nisu menjali glavnu bazu niti demonstracione podatke.

## Kreirane i izmenjene datoteke prethodne administrativne faze
Java putanje su relativne u odnosu na src/main/java/rs/metropolitan/iam.

- Koren: AGENTS.md, PROJECT_STATUS.md, .gitignore; scripts/test.ps1.
- identity: dto/UserForm.java, UserView.java, Option.java;
  service/UserService.java, UserRules.java; web/UserController.java;
  model/User.java; repository/UserRepository.java, RoleRepository.java.
- resource: dto/ResourceForm.java, ResourceView.java; service/ResourceService.java;
  web/ResourceController.java; model/ITResource.java; repository/ITResourceRepository.java.
- audit: service/AuditService.java, model/AuditAction.java.
- common: BusinessException.java, InputValidation.java.
- security: CurrentUser.java, SecurityConfig.java; web/OperationExceptionHandler.java.
- config/DemoResourceInitializer.java.
- UI: templates/users/list.html, users/form.html, resources/list.html,
  resources/form.html, operation-error.html, dashboard.html; static/css/portal.css.
- Testovi: IsolatedPostgresTest, AdministrationIntegrationTest, ValidationTest,
  DemoResourceInitializerTest; prilagođeni postojeći model/context/auth/RBAC/demo testovi;
  src/test/resources/application-test.properties.
- Dokumentacija: docs/administration.adoc, docs/security.adoc,
  docs/database/schema.sql, docs/database/002_administration_audit_actions.sql.

## Ručna provera i testovi
- /login i /dashboard.
- IAM_ADMIN: /admin/users, /admin/users/new, /admin/users/{id}/edit.
- IAM_ADMIN: /admin/resources, /admin/resources/new, /admin/resources/{id}/edit.
- Svi aktivni prijavljeni korisnici: /resources.
- Mutacije su POST forme sa CSRF tokenom; nema DELETE ruta.
- Demo profil i environment lozinke: docs/security.adoc.
- Sve rute, audit i izolovani testovi: docs/administration.adoc.
- Testovi: `powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/test.ps1`.
  Execution policy time se ne menja trajno.

## Poznata ograničenja
- Workflow zahteva i provere vlasništva/podređenosti/samoodobravanja još nisu implementirani.
- Nema prikaza audit istorije i statistike; administrativni zapisi postoje u bazi.
- Nema 2FA, rate limiting-a, e-mail resetovanja ili produkcionih integracija.
- Sesije nisu globalno poništene pri resetovanju lozinke/statusa. Novi servisi
  proveravaju aktuelna ovlašćenja; Dashboard ime/uloge ostaju sesijski snapshot.
- Serijalizacija upisa štiti invarijante, ali ranije otvorene forme nemaju
  optimističku zaštitu od prepisivanja običnih korisničkih podataka.
- Direktni SQL može zaobići servisna pravila i zaštitu audit istorije.
- Demo bootstrap nije radnja prijavljenog korisnika i ne generiše administrativni audit.
- Izolovani test klaster koristi trust samo na loopback interfejsu i nije za stvarne podatke.

## Sledeći zadaci
1. Podnošenje i pregled sopstvenih zahteva uz proveru vlasništva.
2. Odluke rukovodioca uz proveru podređenosti i zabranu samoodobravanja.
3. Transakcijsko realizovanje odobrenog zahteva i audit.
4. Audit pregled, statistika, proširen UI i dokumentacija za odbranu.

Ažurirati ovaj dokument nakon svake završene razvojne faze.

## Razvoj workflow-a — etapa 1
Podnošenje, pregled sopstvenih zahteva, vlasništvo, validacija i audit su implementirani.
Izolovani clean verify: 104 uspešna testa, sedam tabela. Odlučivanje i realizacija su naredne etape iste faze.
Grana: feature/access-request-workflow. Dokumentacija: docs/workflow.adoc.

## Razvoj workflow-a — etapa 2
Odobravanje/odbijanje, trenutna podređenost, IT_SECURITY odluke, zabrana sopstvenih
odluka, povlačenje i pregled svih zahteva su implementirani. Migracija 003 dodaje
dve kolone i proširuje CHECK ograničenja. Izolovani clean verify: 114 uspešnih testova, sedam tabela.
