# IAM Portal — radna pravila

## Trajna jezička pravila
- Sva komunikacija sa korisnikom i izveštaji moraju biti na srpskom jeziku, latinicom.
- Kompletan korisnički interfejs aplikacije mora biti na srpskom jeziku, latinicom.
- Navigacija, dugmad, forme, poruke o greškama i validaciji moraju biti na srpskom jeziku.
- Projektna dokumentacija mora biti na srpskom jeziku.
- Java klase, metode, promenljive, SQL tabele, kolone, tehnički logovi i Git commit poruke ostaju na engleskom jeziku.
- Interne vrednosti statusa i uloga ostaju na engleskom, ali njihov prikaz korisniku mora biti na srpskom.
- Koristiti UTF-8 i ispravne karaktere č, ć, š, ž, đ. Ne prevoditi podatke u bazi niti menjati poslovnu logiku radi prevoda.

## Kontekst i arhitektura
Individualni fakultetski projekat SE201. Ne izmišljati dodatne fakultetske zahteve.
Modularni monolit, paket `rs.metropolitan.iam`, moduli identity, resource, access,
audit i zajednička security/web infrastruktura. Troslojni tok:
Thymeleaf/kontroler → transakcijski servis → Spring Data JPA repozitorijum.
Entiteti ne smeju direktno biti modeli administratorskih formi.

## Tehnologije
Java 21, postojeći Spring Boot 4.2.0, Maven Wrapper, PostgreSQL 19,
Spring Data JPA, Spring Security, BCrypt, Thymeleaf, JUnit/MockMvc.
Bez novih frontend framework-a i nepotrebnih biblioteka.

## Model i poslovna pravila
Tačno sedam tabela: users, roles, user_roles, resources, access_requests,
access_grants, audit_logs. Uloge: EMPLOYEE, MANAGER, IAM_ADMIN, IT_SECURITY, AUDITOR.
Zahtevi: SUBMITTED, APPROVED, REJECTED, COMPLETED, REVOKED; obavezno obrazloženje,
donosilac i vreme odluke; samo odobren zahtev može biti realizovan;
najviše jedan grant po zahtevu. Korisnici imaju više uloga i opcionog rukovodioca.
Bez sopstvenog rukovodioca i ciklusa. Korisnike/resurse deaktivirati, ne brisati.
Samo IAM_ADMIN administrira korisnike i resurse. Bez samodeaktivacije,
uklanjanja sopstvene IAM_ADMIN uloge ili gubitka poslednjeg aktivnog administratora.
Audit i poslovna izmena moraju biti u istoj transakciji.
RequestService proverava vlasništvo, trenutna ovlašćenja i neposrednu podređenost.
MANAGER odlučuje o podređenima; IT_SECURITY o svim tuđim zahtevima. Niko ne odlučuje
o sopstvenom zahtevu. AUDITOR je samo čitalac tuđih zahteva. Podnosilac može povući
SUBMITTED ili APPROVED zahtev pre realizacije, uz očuvanje prethodne odluke.

## Bezbednost
Autorizacija na HTTP i servisnom nivou; za osetljive servise proveriti aktuelni
status i uloge iz baze, ne samo stare authorities iz sesije.
CSRF ostaje uključen; izmene samo POST/PUT/PATCH/DELETE, odjava POST.
Lozinke obrađivati isključivo preko PasswordEncoder-a; nikada u logove, Git,
DTO prikaz ili audit ne upisivati lozinku/hash/tajnu.
IAM_DB_PASSWORD i IAM_DEMO_PASSWORD dolaze iz okruženja.
Demo podaci su opcioni, fiktivni, ponovljivi i ograničeni na dev profil.
Ne menjati privilegije ili lozinke stvarne baze radi testiranja.

## Kod i provere
Ubrizgavanje zavisnosti kroz konstruktor, jasna imena, mali DTO-i, validacija i u kontroleru i u
servisu. Ne koristiti Lombok niti komplikovane generičke obrasce.
Servisne transakcije štite poslovne invarijante i audit; konkurentne izmene
ne smeju zaobići zaštitu administratora i hijerarhije.
Testovi koriste zasebnu lokalnu PostgreSQL instancu/bazu iam_test,
ne iam_db. Pokrenuti scripts/test.ps1; privremeni klaster je Git-ignorisan.
Fizičko čišćenje podataka dozvoljeno je samo u potvrđenoj izolovanoj iam_test bazi.
Proveriti clean verify, sedam tabela, Git diff i odsustvo tajni.

## Git i status
Razvoj iz develop preko smislenih feature grana. Commit poruke prema dogovoru
sa korisnikom; ne praviti veštačke commit-e radi broja. Plan projekta je 10–15
smislenih commit-a tokom celog razvoja. Spajati tek nakon uspešnih provera.
Bez GitHub objavljivanja dok korisnik to ne zatraži.
Posle svake završene razvojne faze ažurirati PROJECT_STATUS.md: funkcionalnosti,
provere, istorija, ograničenja i sledeći zadaci. Ne navoditi neizvršene testove.

## Audit pregled i izveštaji
Audit UI je isključivo za čitanje; nema izmena ili brisanja, ni za administratora.
Audit istorija i globalna statistika zahtevaju aktivnu IAM_ADMIN, IT_SECURITY ili
AUDITOR ulogu i na HTTP i servisnom nivou. Dashboard proverava trenutni status/uloge.
Ne prosleđivati proizvoljan audit details u DTO/UI: dozvoljeni su samo poznati
strukturirani podaci bez tajni. Agregacije izvršavati u bazi, uz ograničene liste
rezultata. Vremenski filteri i dnevne statistike koriste UTC; poslednjih 30 dana
obuhvata danas i prethodnih 29 dana. Ne menjati workflow radi izveštavanja.

## Završna bezbednosna pravila
Promene lozinke, statusa, korisničkog imena i uloga moraju povećati users.security_version
u istoj transakciji. SessionValidityFilter proverava verziju pre HTTP autorizacije;
CurrentUser je proverava u servisima. Ne uvoditi keš koji bi produžio stara ovlašćenja.
Direktne administratorske SQL promene moraju poštovati isti opoziv sesija.
Pri mutaciji korisnički advisory lock (201,1) prethodi resursnom (201,2).
Aplikacija koristi ddl-auto=validate, bez SQL ispisa; migracije radi administrator.
Zaštita audit zapisa u bazi zahteva odvojeno vlasništvo i prava iz SQL 006;
aplikacionom nalogu ne dodeljivati vlasništvo, UPDATE/DELETE/TRUNCATE nad audit_logs
ni članstvo u vlasničkoj ulozi. Vlasnik i superuser ostaju izvan ove granice zaštite.
Za HTTPS postaviti IAM_COOKIE_SECURE=true; ne isključivati HttpOnly, CSRF ili
session fixation zaštitu. Zastarela sesija se ne koristi za automatsko ponavljanje POST-a.
JaCoCo verify meri sav aplikacioni Java kod i zahteva najmanje 80% linija, bez
neopravdanih isključenja. Funkcionalnu matricu voditi odvojeno od pokrivenosti koda.
SQL 005 i 006 provereni su u iam_test; njihova primena u glavnoj bazi je ručni
administratorski korak opisan u docs/security-review.adoc.
## Izolovana završna demonstracija
Showcase podaci zahtevaju dev profil, IAM_SHOWCASE_ENABLED=true i zasebnu bazu
iam_showcase. Ne puniti glavnu iam_db sintetičkom istorijom. Nepoznata neprazna baza
se odbija; inicijalizacija je transakcijska, ponovljiva i ne resetuje lozinke.
Interfejs jasno označava sintetičke podatke. Browser izmene izvršavati u odvojenoj
verifikacionoj kopiji kako početni skup za odbranu ostane očuvan.
SQL 005/006 su 18.12.2026. potvrđeni kao primenjeni u glavnoj bazi; ne ponavljati ih.
