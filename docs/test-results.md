# Rezultati završnog testiranja

16. decembar 2026. Izvršen scripts/test.ps1: Maven clean verify, izolovana PostgreSQL baza iam_test na 127.0.0.1:55432.

**155 testova, 0 neuspeha/grešaka, 0 preskočenih; BUILD SUCCESS.** Potvrđeno sedam tabela. JaCoCo prag 80% linija prolazi.

## JaCoCo 0.8.14

| Metrika | Pokriveno / ukupno | Procenat |
|---|---|---|
| LINE | 819 / 848 | 96.58% |
| BRANCH | 358 / 410 | 87.32% |
| METHOD | 318 / 331 | 96.07% |
| CLASS | 57 / 57 | 100.00% |

Nema ručno isključenih klasa ili modula. Standardno JaCoCo filtriranje kompajlerski generisanog koda ostaje podrazumevano.

## Moduli (zbir svih paketa modula)

| Modul | Linije | Grane | Metode | Klase |
|---|---|---|---|---|
| identity | 206/217 (94.93%) | 78/94 (82.98%) | 76/80 (95.00%) | 10/10 (100.00%) |
| application | 1/3 (33.33%) | 0/0 (n/p) | 1/2 (50.00%) | 1/1 (100.00%) |
| resource | 99/104 (95.19%) | 12/14 (85.71%) | 41/43 (95.35%) | 5/5 (100.00%) |
| audit | 73/75 (97.33%) | 48/56 (85.71%) | 23/23 (100.00%) | 7/7 (100.00%) |
| reporting | 66/66 (100.00%) | 10/10 (100.00%) | 43/43 (100.00%) | 11/11 (100.00%) |
| security | 83/85 (97.65%) | 33/40 (82.50%) | 31/31 (100.00%) | 5/5 (100.00%) |
| access | 198/202 (98.02%) | 125/142 (88.03%) | 74/78 (94.87%) | 8/8 (100.00%) |
| common | 14/14 (100.00%) | 18/20 (90.00%) | 6/6 (100.00%) | 2/2 (100.00%) |
| web | 33/36 (91.67%) | 14/14 (100.00%) | 12/14 (85.71%) | 5/5 (100.00%) |
| config | 46/46 (100.00%) | 20/20 (100.00%) | 11/11 (100.00%) | 3/3 (100.00%) |

HTML: [target/site/jacoco/index.html](../target/site/jacoco/index.html). XML: target/site/jacoco/jacoco.xml. JUnit rezultati: target/surefire-reports.

target je Git-ignorisan. Posle clean verify izveštaji se ponovo generišu. JaCoCo meri izvršavanje Java koda, ne browser JavaScript/CSS niti SQL privilegije.

## Funkcionalna sledljivost

48/48 privremenih zahteva (100%) ima povezani uspešni test. Svaka referenca klase i metoda proverena je u stvarnom Surefire XML izlazu. Zvanična fakultetska specifikacija nije dostupna.

Matrica: [requirements-traceability.md](requirements-traceability.md). Procenat znači najmanje jednu odgovarajuću automatizovanu proveru po zahtevu, ne iscrpnost svih scenarija.

## Obim provera

- Postojeći model, validacija, svih pet uloga i kombinacije, workflow, audit, statistika i UI renderovanje.
- Novi regresioni testovi: opoziv sesija, session fixation, zaglavlja, rollback lozinke/verzije, SQL/XSS unos, granice paginacije, konkurentni opoziv uloge, migracija i privilegije audita.
- Odvojena stvarna Chromium provera svih pet demo uloga i workflow-a, sa ograničenim aplikacionim SQL nalogom; detalji u security-review.adoc.
- Testovi ne menjaju glavnu iam_db. Ograničavanje njenih privilegija ostaje ručni administratorski korak.
