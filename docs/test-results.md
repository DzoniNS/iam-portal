# Završni rezultati testiranja — 18.12.2026.

Maven clean verify: 161 test, 0 neuspeha, 0 grešaka, 0 preskočenih. BUILD SUCCESS.

Izolovana iam_test baza na 127.0.0.1:55432, sedam tabela. Posle zaustavljanja aplikacije izvršen je završni clean verify direktno iz korena projekta.

| Pokazatelj | Pokriveno / ukupno | Procenat |
|---|---:|---:|
| INSTRUCTION | 6187 / 6410 | 96,52% |
| BRANCH | 415 / 470 | 88,30% |
| LINE | 874 / 905 | 96,57% |
| COMPLEXITY | 501 / 571 | 87,74% |
| METHOD | 321 / 336 | 95,54% |
| CLASS | 58 / 59 | 98,31% |

Nema isključenja. JaCoCo prag od 80% linija je zadovoljen. ShowcaseUiAdvice nije pokriven JUnit testovima; njegova oznaka je proverena stvarnim Chromium prikazom i ne računa se kao JaCoCo pokrivenost.

| Java paket | Pokrivene linije | Ukupno |
|---|---:|---:|
| rs/metropolitan/iam/identity/dto | 14 | 14 |
| rs/metropolitan/iam | 1 | 3 |
| rs/metropolitan/iam/resource/service | 44 | 44 |
| rs/metropolitan/iam/resource/web | 28 | 33 |
| rs/metropolitan/iam/audit/dto | 17 | 17 |
| rs/metropolitan/iam/resource/repository |  | 0 |
| rs/metropolitan/iam/resource/dto | 8 | 8 |
| rs/metropolitan/iam/reporting/service | 18 | 18 |
| rs/metropolitan/iam/audit/web | 5 | 5 |
| rs/metropolitan/iam/resource/model | 19 | 19 |
| rs/metropolitan/iam/security/authorization |  | 0 |
| rs/metropolitan/iam/access/model | 62 | 64 |
| rs/metropolitan/iam/identity/web | 34 | 45 |
| rs/metropolitan/iam/common | 14 | 14 |
| rs/metropolitan/iam/reporting/repository | 29 | 29 |
| rs/metropolitan/iam/access/web | 32 | 34 |
| rs/metropolitan/iam/access/dto | 7 | 7 |
| rs/metropolitan/iam/identity/model | 48 | 48 |
| rs/metropolitan/iam/identity/service | 110 | 110 |
| rs/metropolitan/iam/web | 33 | 36 |
| rs/metropolitan/iam/access/repository |  | 0 |
| rs/metropolitan/iam/identity/repository |  | 0 |
| rs/metropolitan/iam/access/service | 97 | 97 |
| rs/metropolitan/iam/audit/service | 25 | 26 |
| rs/metropolitan/iam/reporting/dto | 11 | 11 |
| rs/metropolitan/iam/security | 83 | 85 |
| rs/metropolitan/iam/reporting/web | 8 | 8 |
| rs/metropolitan/iam/audit/model | 26 | 27 |
| rs/metropolitan/iam/audit/repository |  | 0 |
| rs/metropolitan/iam/config | 101 | 103 |

Novi ShowcaseIntegrationTest: completeFixtureHasExpectedCountsDatesAndValidRelationships, restartPreservesPasswordChangesAndDoesNotDuplicateData, mainDatabaseIsRejectedBeforeAnyWrite, existingDataIsNeverAdoptedOrModified, invalidPasswordLeavesDatabaseEmpty, failureRollsBackEntireFixtureIncludingMarker.

Prethodna faza: 155 testova i 96,58% linija. Funkcionalna matrica ostaje odvojena i privremena, nije zvanična lista fakultetskih zahteva.

Stvarna Chromium provera: prijava/POST odjava pet uloga, podnošenje tri zahteva,
odobravanje rukovodioca, realizacija administratora, odbijanje IT bezbednosti,
povlačenje podnosioca, pristupi, audit/statistika i zabrana administracije auditoru.
Izolovana verifikaciona baza nakon provere ima 33 zahteva/13 pristupa i sedam novih
audit aktivnosti. Trajni početni demonstracioni skup ostaje na 30/12.
Sačuvano 18 PNG snimaka. Završna provera teksta naslova JaCoCo stranice u pomoćnoj
browser skripti prvobitno je očekivala velika slova IAM; stvarni naslov je
iam-portal. Stranica je zatim neposredno pregledana i snimljena, bez ponavljanja
poslovnih akcija. To nije greška aplikacije niti neuspeh Maven testa.
