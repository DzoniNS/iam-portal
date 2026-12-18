# IAM Portal — SE201

Individualni fakultetski projekat za upravljanje identitetima i pristupom simuliranim
IT resursima. Obuhvata prijavu, pet uloga, administraciju korisnika i resursa,
podnošenje, odobravanje, odbijanje, povlačenje i realizaciju zahteva, audit i statistiku.
Realizacija ne povezuje aplikaciju sa spoljnim sistemima.

## Tehnologije i arhitektura

Java 21 (provereno na Eclipse Temurin 21.0.13), Spring Boot 4.2.0, Spring Security 7.2.0,
Spring Framework 7.1.0, Hibernate 7.4.15.Final, Thymeleaf 3.1.7.RELEASE,
PostgreSQL 19, pgJDBC 42.7.14, Tomcat 11.0.30, JaCoCo 0.8.14.
Verzije zavisnosti određuju `pom.xml` i Spring Boot BOM; Maven Wrapper koristi
Maven 3.10.2 (Wrapper 3.3.4), prema `.mvn/wrapper/maven-wrapper.properties`.

Modularni monolit u paketu `rs.metropolitan.iam`: `identity`, `resource`, `access`,
`audit`, `reporting`, uz zajedničke `security`, `web`, `config` i `common` klase.
Tok je Thymeleaf/kontroler → transakcijski servis → JPA repozitorijum.
Sedam tabela: users, roles, user_roles, resources, access_requests, access_grants,
audit_logs. Forme koriste DTO klase. CSRF i serverska autorizacija ostaju uključeni.

## Instalacija na novom Windows računaru

1. Instalirati JDK 21 i PostgreSQL 19 sa komandnim alatima i pgAdmin-om.
   Postaviti `JAVA_HOME` na JDK direktorijum i dodati njegov `bin` u PATH.
2. Raspakovati projekat, na primer u `C:\Projects\iam-portal`. Prvo Maven
   preuzimanje zavisnosti zahteva internet; interfejs ne koristi spoljne CDN-ove.
3. Kao PostgreSQL administrator u pgAdmin-u kreirati LOGIN ulogu `iam_user`, bez
   superuser/createdb/createrole prava i članstva u drugim ulogama. Lozinku uneti
   kroz pgAdmin polje za lozinku, ne kroz SQL datoteku u projektu.
4. Kreirati praznu bazu `iam_db`. U Query Tool-u povezanom sa tom bazom, kao
   administrator izvršiti **`docs/database/schema.sql`, zatim
   `docs/database/006_application_privileges.sql`**. Prvu skriptu izvršiti u jednoj
   transakciji. Aktuelna šema već sadrži promene 003, 004 i 005: njih ne dodavati
   ponovo pri novoj instalaciji. SQL 006 prenosi vlasništvo na NOLOGIN `iam_owner`.
5. U Windows promenljivama okruženja podesiti `IAM_DB_PASSWORD` za `iam_user`.
   Ponovo otvoriti terminal/IntelliJ da bi nasledio promenljivu.
6. U korenu projekta pokrenuti `.\mvnw.cmd spring-boot:run` i otvoriti
   `http://localhost:8080/login`. Hibernate koristi `ddl-auto=validate` i ne menja šemu.

Postojeća starija instalacija koristi numerisane migracije prema stanju šeme;
`scripts/apply-main-migrations.ps1` automatizuje backup i 005/006, uz interaktivnu
administratorsku lozinku. Ne pokretati `schema.sql` preko postojećih tabela.
Primenjene migracije ne treba ponavljati. Detalji: `docs/database/apply-main-migrations.md`.

## Promenljive okruženja i demonstracija

| Promenljiva | Namena |
|---|---|
| IAM_DB_PASSWORD | Lozinka SQL aplikacionog naloga; obavezna za glavnu bazu |
| SPRING_PROFILES_ACTIVE | `dev` samo za razvoj; podrazumevani profil nema demo inicijalizaciju |
| IAM_DEMO_ENABLED | `true` opciono kreira osnovnih pet naloga i pet resursa u dev profilu |
| IAM_DEMO_PASSWORD | Inicijalna lozinka novih fiktivnih naloga, najmanje 12 znakova i najviše 72 UTF-8 bajta |
| IAM_SHOWCASE_ENABLED | `true` izričito uključuje sintetički skup u zasebnoj bazi `iam_showcase` |
| IAM_COOKIE_SECURE | `true` pri HTTPS pristupu; za lokalni HTTP podrazumevano `false` |

Vrednosti lozinki ne čuvati u skriptama, Git-u ili dokumentaciji. Postojeća demo
inicijalizacija ne resetuje lozinke niti odnose već kreiranih korisnika.
Za prvi pristup praznoj glavnoj razvojnoj bazi opciono uključiti `dev`,
`IAM_DEMO_ENABLED=true` i `IAM_DEMO_PASSWORD`, pa nakon inicijalizacije isključiti flag.

Za završnu prezentaciju preporučuje se isključivo odvojeno okruženje:

```powershell
cd C:\Projects\iam-portal
$env:IAM_SHOWCASE_ENABLED='true'
# IAM_DEMO_PASSWORD postaviti kroz Windows promenljive okruženja, bez vrednosti u komandi.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/start-showcase.ps1
```

Pre toga izgraditi projekat komandom `.\mvnw.cmd -DskipTests package` ili
pokrenuti testove prema uputstvu u nastavku. Skripta kreira sopstveni klaster u ignorisanom
`.showcase-postgres`, bazu na 127.0.0.1:55433 i aplikaciju na 127.0.0.1:8081.
Ovaj klaster ima lokalnu trust autentifikaciju i namenjen je samo fiktivnim
podacima na ličnom razvojnom računaru. Nije za deljeni server niti produkciju.
Ne menja glavnu PostgreSQL instalaciju ili njenu autentifikaciju. Aplikacija i ovde
koristi ograničen `iam_user`, odvojeno vlasništvo i `ddl-auto=validate`.

| Nalog | Uloga |
|---|---|
| stefan | EMPLOYEE |
| bojan | MANAGER |
| nikola | IAM_ADMIN |
| filip | IT_SECURITY |
| milan | AUDITOR |
| ana | MANAGER |
| jelena, marko, ivana, petar, marija, luka, tamara, dusan, sara | EMPLOYEE |

Bojan je Stefanov, Nikolin, Filipov, Milanov i Anin rukovodilac; Ana rukovodi
ostalih devet zaposlenih. Inicijalni skup ima 15 korisnika, 5 uloga, 10 resursa,
30 zahteva (6 podnetih, 5 odobrenih, 12 realizovanih, 4 odbijena, 3 povučena),
12 pristupa i 91 audit događaj. Vremena su sintetička, raspoređena kroz prethodnih
30 UTC dana, a interfejs nosi vidljivu oznaku. Ovo je uvoz izolovane testne fixture,
ne poslovni API niti retroaktivna promena glavne audit istorije.

Inicijalizacija je jedna transakcija sa zaključavanjem. Marker u audit zapisu
sprečava ponovno dodavanje skupa. Neprazna nepoznata baza se odbija bez izmene.
Ponovno pokretanje ne resetuje lozinke, odnose, datume ili naknadne aktivnosti.
Ne uključivati istovremeno osnovni demo i showcase inicijalizaciju.
Stefan nema zahteve za resurse 4–10, koji ostaju dostupni za odbranu.

Za zaustavljanje koristiti PID iz poruke skripte, a PostgreSQL klaster po potrebi
zaustaviti njegovim `pg_ctl -D .showcase-postgres -m fast -w stop` (nikada glavnim
direktorijumom PostgreSQL podataka).

## Automatizovano testiranje i izveštaji

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/test.ps1
```

Skripta izvršava `clean verify` u zasebnoj `iam_test` bazi na 127.0.0.1:55432,
zatim zaustavlja testni klaster. Ne koristiti glavnu bazu za testove. Zaustaviti
aplikaciju ako koristi JAR iz `target`, jer Windows sprečava njegovo brisanje.

Završna provera obuhvatila je 161 uspešan test. JaCoCo je izmerio 96,57% linija,
88,30% grana, 95,54% metoda i 98,31% klasa.
HTML izveštaj je u `target/site/jacoco/index.html`, a XML u `target/site/jacoco/jacoco.xml`.
JUnit rezultati: `target/surefire-reports`. `verify` zahteva najmanje 80% linija
bez isključivanja aplikacionih klasa. Konačne izmerene rezultate sadrže
`docs/test-results.md` i `PROJECT_STATUS.md`. Funkcionalna matrica u
`docs/requirements-traceability.md` je privremena, odvojena od pokrivenosti koda.

## Ograničenja

Simulirana realizacija, bez produkcionih integracija, 2FA i ograničenja učestalosti
prijava. Audit zaštita ne ograničava PostgreSQL superuser/vlasnika. Opoziv sesije
važi od narednog HTTP zahteva; više instanci zahteva organizovanje HTTP sesija.
Nije sproveden nezavisan penetracioni test. Screenshotovi i browser provere
predstavljaju konkretne demonstrirane tokove, ne iscrpnu proveru svakog pregledača.
Detalji: `docs/security-review.adoc`, `docs/workflow.adoc` i `docs/demo-scenario.md`.
