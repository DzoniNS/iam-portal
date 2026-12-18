# Privremena matrica sledljivosti zahteva

Osnova: postojeća dokumentacija, implementacija i zahtevi iz razvoja IAM Portala.
Zvanična fakultetska lista zahteva nije pronađena u projektu. Oznake FR su lokalne,
privremene i moraju se kasnije uskladiti sa fakultetskom dokumentacijom.

Kriterijum „automatski pokriven”: postoji odgovarajući test ponašanja i prolazi u
završnom clean verify. To nije tvrdnja da su iscrpljene sve kombinacije ulaza.
Funkcionalna pokrivenost broji zahteve, a JaCoCo broji izvršene delove Java koda.
Procenti nisu međusobno zamenljivi. Browser scenariji su posebno opisani u security-review.adoc.

| ID | Zahtev | Implementacija | Automatizovani test (klasa#metod) | Očekivano ponašanje | Rezultat | Pokrivenost |
|---|---|---|---|---|---|---|
| FR-01 | Prijava iz baze | DatabaseUserDetailsService | `AuthenticationIntegrationTest#loginUsesPostgresAndDashboardShowsNameAndRoles` | Važeći nalog dobija sesiju i svoje podatke | Prošao | Automatski |
| FR-02 | Pogrešni kredencijali | SecurityConfig | `AuthenticationIntegrationTest#wrongPasswordFailsWithGenericMessage` | Prijava odbijena, generička poruka | Prošao | Automatski |
| FR-03 | Deaktivirani nalozi | DatabaseUserDetailsService | `AuthenticationIntegrationTest#inactiveUserCannotLogin` | Nema prijave deaktiviranog naloga | Prošao | Automatski |
| FR-04 | Bezbedna odjava | SecurityConfig | `AuthenticationIntegrationTest#logoutRequiresCsrfAndInvalidatesSession` | POST sa CSRF poništava sesiju | Prošao | Automatski |
| FR-05 | Opoziv sesija posle deaktivacije | User, SessionValidityFilter | `AuthenticationIntegrationTest#deactivationRevokesEveryExistingSessionEvenAfterReactivation` | Stare sesije ostaju nevažeće i posle reaktivacije | Prošao | Automatski |
| FR-06 | Opoziv posle resetovanja lozinke | UserService, SessionValidityFilter | `AuthenticationIntegrationTest#administrativePasswordResetRevokesSessionAndOldPassword` | Stara lozinka i sesija više ne rade | Prošao | Automatski |
| FR-07 | Promena uloga i sesija | UserService, SessionValidityFilter | `AuthenticationIntegrationTest#roleChangeInvalidatesOldSessionBeforeHttpAuthorization` | Nova prijava dobija nove uloge | Prošao | Automatski |
| FR-08 | Višestruke uloge pri prijavi | DatabaseUserDetailsService | `AuthenticationIntegrationTest#loginLoadsAllRolesFromDatabase` | Učitane sve dodeljene uloge | Prošao | Automatski |
| FR-09 | Kreiranje, pretraga i filteri korisnika | UserService | `AdministrationIntegrationTest#createSearchFilterAndAudit` | Sačuvan korisnik, filtrirani rezultati i audit | Prošao | Automatski |
| FR-10 | Jedinstveni i obavezni podaci | UserService, UserForm | `AdministrationIntegrationTest#validatesUniqueFieldsRolesAndRequiredFieldsAtServiceLevel` | Neispravne i duple vrednosti odbijene | Prošao | Automatski |
| FR-11 | Izmena korisnika bez prepisivanja kredencijala | UserController | `AdministrationIntegrationTest#httpCreatesAndUpdatesUserWithoutCredentialBinding` | Dozvoljena polja se menjaju; hash/status se ne vezuju iz forme | Prošao | Automatski |
| FR-12 | Uloge, rukovodilac i aktivacija | UserService | `AdministrationIntegrationTest#rolesManagerAndStatusChangesAreAudited` | Promene sačuvane sa audit zapisima | Prošao | Automatski |
| FR-13 | Zaštita administratora | UserRules, UserService | `AdministrationIntegrationTest#forbidsSelfDeactivationRoleRemovalAndLastAdminLoss` | Bez samodeaktivacije, uklanjanja sopstvene uloge ili gubitka poslednjeg admina | Prošao | Automatski |
| FR-14 | Hijerarhija bez ciklusa | UserRules | `AdministrationIntegrationTest#rejectsSelfManagementAndLongerCycle` | Sopstveni rukovodilac i ciklusi odbijeni | Prošao | Automatski |
| FR-15 | Administratorski reset lozinke | UserService | `AdministrationIntegrationTest#passwordResetIsBcryptAndAuditDoesNotContainSecret` | BCrypt hash, audit bez tajne | Prošao | Automatski |
| FR-16 | Samo administrator upravlja nalozima | UserService, SecurityConfig | `AdministrationIntegrationTest#serviceRejectsNonAdminAndStaleAdminSession` | Neovlašćen i zastareli admin ne može menjati naloge | Prošao | Automatski |
| FR-17 | Katalog aktivnih resursa | ResourceService | `AdministrationIntegrationTest#allNonAdminRolesCanReadActiveCatalogButCannotModify` | Sve aktivne uloge čitaju aktivne resurse, bez administrativne izmene | Prošao | Automatski |
| FR-18 | Upravljanje resursima i čuvanje istorije | ResourceService | `AdministrationIntegrationTest#resourceChangesAreAuditedAndPreserveHistoricalRequests` | Izmena/deaktivacija čuva stare veze i audit | Prošao | Automatski |
| FR-19 | Validacija resursa, bez fizičkog brisanja | ITResource, ResourceService | `AdministrationIntegrationTest#resourceServiceValidatesFieldsUniquenessAndPhysicalDeletion` | Neispravan resurs, duplikat i brisanje odbijeni | Prošao | Automatski |
| FR-20 | Podnošenje, sopstveni pregled i pretraga | RequestService | `WorkflowIntegrationTest#submissionOwnershipSearchAndAudit` | SUBMITTED, vlasnik iz sesije, sopstveni rezultati i audit | Prošao | Automatski |
| FR-21 | Obrazloženje i aktivan resurs | RequestService | `WorkflowIntegrationTest#rejectsMissingJustificationAndInactiveResource` | Bez obrazloženja ili za neaktivan resurs nema upisa | Prošao | Automatski |
| FR-22 | Aktivan neposredni rukovodilac | RequestService | `WorkflowIntegrationTest#requiresActiveManagerWithCurrentRole` | Bez odgovarajućeg rukovodioca nema zahteva | Prošao | Automatski |
| FR-23 | Bez duplih aktivnih zahteva | RequestService | `WorkflowIntegrationTest#concurrentSubmissionsCreateOneRequest` | Istovremeni pokušaji stvaraju samo jedan zahtev | Prošao | Automatski |
| FR-24 | Nepoverljiv ID podnosioca i HTTP zaštita | RequestController | `WorkflowIntegrationTest#realPagesCsrfAndUntrustedRequesterId` | Klijent ne bira vlasnika; CSRF i autorizacija važe | Prošao | Automatski |
| FR-25 | Odluka rukovodioca i istorija | RequestService | `WorkflowIntegrationTest#managerApprovalRecordsDecisionAndAudit` | Nadležni rukovodilac odobrava uz izvršioca, vreme i audit | Prošao | Automatski |
| FR-26 | Trenutna podređenost i uloge | RequestService | `WorkflowIntegrationTest#currentHierarchyAndCurrentRolesAreRequired` | Nepodređen ili oduzeta uloga ne dozvoljava odluku | Prošao | Automatski |
| FR-27 | IT bezbednost i revizor | RequestService | `WorkflowIntegrationTest#securityDecidesUnrelatedRequestsButAuditorCannot` | IT_SECURITY odlučuje o tuđim zahtevima; AUDITOR ne može | Prošao | Automatski |
| FR-28 | Zabrana samoodlučivanja | RequestService | `WorkflowIntegrationTest#multipleRolesNeverAllowSelfDecision` | Kombinovane uloge ne dozvoljavaju sopstvenu odluku | Prošao | Automatski |
| FR-29 | Odbijanje i ponovno podnošenje | RequestService | `WorkflowIntegrationTest#rejectionNeedsReasonAndAllowsResubmission` | Obavezno obrazloženje; novi zahtev posle odbijanja dozvoljen | Prošao | Automatski |
| FR-30 | Povlačenje pre realizacije | RequestService | `WorkflowIntegrationTest#withdrawalPreservesApprovalAndAllowsResubmission` | REVOKED čuva prethodnu odluku, dozvoljava novi zahtev | Prošao | Automatski |
| FR-31 | Realizacija i evidencija pristupa | RequestService, AccessGrant | `WorkflowIntegrationTest#fulfillmentRecordsGrantActorTimeAndAudit` | Jedan grant, administrator, vreme, COMPLETED i audit | Prošao | Automatski |
| FR-32 | Samo odobreni zahtevi | RequestService | `WorkflowIntegrationTest#submittedRejectedAndRevokedRequestsCannotBeCompleted` | Neodobren zahtev se ne realizuje | Prošao | Automatski |
| FR-33 | Aktivni korisnik i resurs pri realizaciji | RequestService | `WorkflowIntegrationTest#fulfillmentRequiresActiveUserAndResource` | Deaktivacija blokira realizaciju | Prošao | Automatski |
| FR-34 | Bez ponovnog pristupnog prava | RequestService | `WorkflowIntegrationTest#duplicateGrantAcrossDifferentHistoricalRequestsIsRejected` | Drugi grant istom korisniku za isti resurs odbijen | Prošao | Automatski |
| FR-35 | Konkurentna realizacija | RequestService | `WorkflowIntegrationTest#concurrentFulfillmentProducesExactlyOneGrant` | Tačno jedna realizacija | Prošao | Automatski |
| FR-36 | Atomarnost workflow-a i audita | RequestService, AuditService | `WorkflowIntegrationTest#fulfillmentRollsBackGrantStatusAndAudit` | Greška audita vraća grant i status | Prošao | Automatski |
| FR-37 | Pretraga audit istorije | AuditService | `ReportingIntegrationTest#auditSearchFiltersSortAndPagination` | Filteri, redosled i paginacija daju tačne rezultate | Prošao | Automatski |
| FR-38 | Audit samo za čitanje | AuditController, SecurityConfig | `ReportingIntegrationTest#auditReadAllowedRolesAndMutationsAlwaysDenied` | Tri dozvoljene uloge čitaju; HTTP izmene zabranjene | Prošao | Automatski |
| FR-39 | Bez tajni u audit prikazu | AuditView | `ReportingIntegrationTest#arbitraryDetailsNeverReachHtmlOrDto` | Proizvoljni details ne izlazi u DTO/HTML | Prošao | Automatski |
| FR-40 | Povlačenje vidljivo u izveštajima | RequestService, StatisticsService | `ReportingIntegrationTest#withdrawalAppearsInSearchAndStatistics` | REQUEST_REVOKED i odgovarajući brojač | Prošao | Automatski |
| FR-41 | Dashboard sa kombinovanim ulogama | DashboardService | `ReportingIntegrationTest#multipleRolesCombinePanelsWithoutDuplicatingGlobalData` | Dostupni paneli bez dupliranja globalnih podataka | Prošao | Automatski |
| FR-42 | Zabrana globalnih podataka običnim korisnicima | StatisticsService, AuditService | `ReportingIntegrationTest#staleRoleAndInactiveAccountAreDenied` | Aktuelni status i uloge obavezni | Prošao | Automatski |
| FR-43 | Zajednički prikazi i prazna stanja | Thymeleaf, UiModelAdvice | `ReportingIntegrationTest#sharedLayoutRendersFormsListsEmptyStatesAndActiveNavigation` | Forme i prazne liste se renderuju uz odgovarajuću navigaciju | Prošao | Automatski |

| FR-44 | Globalna statistika svih pet statusa | StatisticsService, StatisticsRepository | `ReportingIntegrationTest#globalStatisticsUsesAllFiveStatusesAndDatabaseCounts` | Tačni brojevi korisnika, resursa, zahteva, pristupa i popularnosti | Prošao | Automatski |
| FR-45 | Dnevna statistika i dani bez zahteva | StatisticsRepository | `ReportingIntegrationTest#dailyBoundsAreUtcInclusiveAndMissingDaysAreZero` | Poslednjih 30 UTC dana uključuje nule i tačne granice | Prošao | Automatski |
| FR-46 | Izolacija podataka na Dashboard-u | DashboardService | `ReportingIntegrationTest#employeeAndManagerNeverReceiveGlobalOrOthersData` | Zaposleni vidi svoje, rukovodilac i podređene; bez globalnih podataka | Prošao | Automatski |
| FR-47 | Fiktivni demo nalozi i rukovodilac | DemoDataInitializer | `DemoDataInitializerTest#createsFiveFictionalAccountsWithCorrectRolesAndManager` | Pet naloga sa odgovarajućim ulogama i odnosima | Prošao | Automatski |
| FR-48 | Ponovljiva inicijalizacija resursa | DemoResourceInitializer | `DemoResourceInitializerTest#createsFiveResourcesAndDoesNotOverwriteExistingOnes` | Pet resursa bez prepisivanja postojećih | Prošao | Automatski |

Dodatne regresione provere, izvan procenta funkcionalnih zahteva: session fixation,
HTTP zaglavlja, SQL/XSS ulazi, paginacija, bazne privilegije audita, ponovljiva
migracija, poslednji administrator pri konkurenciji i rollback opoziva sesija.

Rezultat matrice: **48/48 (100%) privremeno definisanih zahteva ima povezanu
uspešnu automatizovanu proveru**. Ovo nije procenat svih mogućih test scenarija
niti potvrda usklađenosti sa još nedostavljenom zvaničnom specifikacijom.

## Dodatne provere demonstracione pripreme

ShowcaseIntegrationTest ima šest uspešnih testova tačnih brojeva i odnosa,
ponovljivosti i očuvanja lozinki, zabrane glavne baze, odbijanja postojećih podataka,
validacije lozinke i transakcionog rollback-a. To su zahtevi za razvojni demo alat,
vođeni odvojeno od prethodnih 48 funkcionalnih IAM zahteva i njihovog procenta.
