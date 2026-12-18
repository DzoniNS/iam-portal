# Primena migracija 005 i 006 na lokalnu bazu

U PowerShell konzoli pokrenuti:

```powershell
cd C:\Projects\iam-portal
.\scripts\apply-main-migrations.ps1
```

Potrebni su PostgreSQL 19 alati, Java 21, Maven Wrapper i postojeća promenljiva
`IAM_DB_PASSWORD`. Skripta skriveno traži lozinku naloga `postgres`. Ne unositi
lozinku kao argument komande. Windows administratorska konzola obično nije
potrebna; PostgreSQL nalog mora imati superuser pravo koje zahteva SQL 006.

Lozinka se koristi samo u memoriji i privremenoj procesnoj promenljivoj
`PGPASSWORD` za PostgreSQL alate. Ne upisuje se u datoteke ili istoriju komandi.
Promenljiva se uklanja pre pokretanja Maven/Java procesa i prethodno okruženje
se vraća pri izlasku. Ne pokretati skriptu uz PowerShell debug/trace ispis.

Skripta proverava pristup i sedam tabela, zaustavlja prepoznate IAM Java procese
(ne PostgreSQL), pravi novi Custom backup u `C:\IAM-Backup`, proverava arhivu
komandom `pg_restore --list`, zatim izvršava postojeće SQL 005 i 006 redom.
Ako port 8080 koristi neprepoznat proces, prekida rad umesto zaustavljanja tog
procesa. U tom slučaju zaustaviti IAM kroz IntelliJ i ponoviti skriptu.

Obe migracije su ponovljive. Greška bilo kog PostgreSQL alata prekida postupak.
Svaka migracija ima sopstvenu transakciju: ako 006 ne uspe, uspešna 005 ostaje
primenjena. Ne radi se automatski restore niti brisanje podataka. Backup baze
ne sadrži globalne PostgreSQL uloge; `--list` potvrđuje čitljivost kataloga arhive,
ali nije proba kompletnog vraćanja baze.

Posle migracija proveravaju se kontrolni otisci poslovnih podataka, broj tabela,
nova kolona, vlasništvo i audit privilegije. Zatim se aplikacija pakuje bez
izvršavanja testova, pokreće sa podrazumevanim profilom (bez demo inicijalizacije)
i proverava HTTP 200 i login forma na `http://localhost:8080/login`.
Startup logovi ostaju van repozitorijuma, uz backup. Skripta prikazuje PID
pokrenute aplikacije. PostgreSQL server ostaje uključen i pri neuspehu.

Na razvojnom računaru migracije su primenjene 18.12.2026. Vlasništvo, prava i
kolona security_version su provereni. Za ovu instalaciju skriptu ne treba ponavljati.
