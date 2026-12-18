# Demonstracija za odbranu — približno 5–7 minuta

Koristiti izolovanu aplikaciju `http://127.0.0.1:8081/login`. Pre početka pokrenuti
`scripts/start-showcase.ps1` prema README-u. Lozinka dolazi iz `IAM_DEMO_PASSWORD`;
ne prikazivati je na slajdu, snimku ekrana ili u terminalu. Na ekranima je jasno
označeno da su istorijski događaji sintetički i da nema spoljnih integracija.

1. **0:00–0:45 — uvod i zaposleni.** Objasniti troslojni modularni monolit i sedam
   tabela. Prijaviti Stefana; pokazati njegov Dashboard i katalog. Podneti zahtev
   za **Microsoft 365 – SharePoint** sa smislenim obrazloženjem. Zabeležiti ID.
2. **0:45–1:40 — rukovodilac.** Odjaviti Stefana POST odjavom, prijaviti Bojana.
   Otvoriti Zahteve podređenih i detalje novog zahteva. Odobriti ga; pokazati
   status, donosioca odluke i vreme. Objasniti zabranu sopstvenih odluka.
3. **1:40–2:40 — administrator.** Prijaviti Nikolu. Otvoriti Realizaciju zahteva,
   realizovati isti zahtev uz potvrdu. Prikazati Dodeljene pristupe. Naglasiti da
   je ovo evidencija/simulacija i da se stvarni Microsoft sistem ne poziva.
4. **2:40–3:40 — bezbednost i povlačenje.** Stefan podnosi drugi zahtev za
   **Service Desk – Operator Access**. Filip ga odbija uz razlog. Stefan zatim
   podnosi zahtev za **Active Directory – Shared Folder** i povlači ga pre odluke.
5. **3:40–4:40 — auditor.** Prijaviti Milana, prikazati sve zahteve, filtriranje
   audit istorije i statistiku prethodnih 30 dana. Direktno otvoriti `/admin/users`
   i pokazati 403. Sakrivena navigacija nije jedina zaštita: postoje i HTTP i servisne provere.
6. **4:40–5:40 — administracija i kvalitet.** Nikola pokazuje korisnike, uloge,
   rukovodioce i katalog. Objasniti deaktivaciju umesto brisanja i opoziv starih
   sesija. Otvoriti JaCoCo HTML i prikazati stvarni rezultat iz poslednjeg verify.
7. **5:40–6:30 — završetak.** Prikazati README, matricu zahteva i Git istoriju bez
   ličnih e-mail adresa. Navesti ograničenja: simulacija, bez 2FA, lokalne HTTP
   sesije i granica audit zaštite prema vlasniku/superuser-u.

Početni skup sadrži 30 zahteva i 12 pristupa. Ovaj scenario dodaje tri zahteva i
jedan pristup, zato očekivani zbir nakon prve demonstracije postaje 33/13.
Ponovno pokretanje ne briše te aktivnosti. Za narednu odbranu koristiti još
slobodan resurs ili zasebno novo demonstraciono okruženje; ne brisati audit istoriju.
Prvih deset korisničkih parova/resursa u fixture-u je jedinstveno. Stefanove
početne aktivnosti koriste prva tri resursa, a resursi 4–10 ostaju slobodni.
