# TUC Lines — Σύστημα Ακτοπλοϊκών Κρατήσεων

ΠΛΗ302 · Ομάδα 7 · Φάση ΙΙΙ (λεπτομερής σχεδιασμός και υλοποίηση)

## Απαιτήσεις
- JDK 17 ή νεότερο
- Maven 3.8+ (ή το IDE σας: IntelliJ / Eclipse / NetBeans ανοίγουν το `pom.xml` ως project)

## Εκτέλεση
Αν δεν έχετε εγκατεστημένο Maven, χρησιμοποιήστε το `mvnw` (Windows: `.\mvnw`), που το κατεβάζει μόνο του την πρώτη φορά.

**Windows PowerShell** (το `-Dexec.args=...` μπαίνει **ολόκληρο** σε εισαγωγικά):
```powershell
mvn test                                              # 76 εκτελέσεις αυτόματων ελέγχων
mvn compile exec:java                                 # ανοίγει την εφαρμογή (Swing)
mvn compile exec:java "-Dexec.args=--reset"           # εφαρμογή με καθαρά δεδομένα επίδειξης
mvn compile exec:java "-Dexec.args=--reset --simulate 96"   # χωρίς παράθυρο: 4 ημέρες (96 ωριαία βήματα) στην κονσόλα
mvn compile exec:java "-Dexec.mainClass=gr.tuc.tuclines.app.DemoDataGenerator"   # εισαγωγή data/legacy + δεδομένα επίδειξης → data/seed
mvn compile exec:java "-Dexec.mainClass=gr.tuc.tuclines.tools.MockDump"          # αποθηκεύει ό,τι δίνει ο διακομιστής στο data/mock-dump
mvn compile exec:java "-Dexec.mainClass=gr.tuc.tuclines.tools.HoldGapReport" "-Dexec.args=data/scenarios/offline-scenario.json"   # διαστήματα RESERVE → ISSUE
mvn package                                           # target/tuclines-0.1.0.jar
java -jar target/tuclines-0.1.0.jar                   # εκτέλεση του jar
```
**Linux / macOS / Git Bash**: οι ίδιες εντολές, με εισαγωγικά μόνο στην τιμή, π.χ. `-Dexec.args="--reset"`.

Επιλογές της `Main`: χωρίς επιλογές ανοίγει το GUI· `--reset` επαναφέρει τα δεδομένα από το seed· `--console` δείχνει σύνοψη στην κονσόλα· `--simulate N` τρέχει N βήματα στην κονσόλα.

## Εξωτερικές υπηρεσίες του μαθήματος
Το `config.properties` (δεν ανεβαίνει στο Git· πρότυπο: `config.properties.example`) ορίζει πού μιλά η εφαρμογή:

| Ρύθμιση | Τιμή |
| --- | --- |
| `services.simulated=true` | τοπικό σενάριο `data/scenarios/offline-scenario.json`, χωρίς δίκτυο (προεπιλογή) |
| `services.simulated=false` | ο διακομιστής του μαθήματος (`http://147.27.70.44:8000`) μέσω του `tucmock-client.jar` |
| `services.apiKey` | το κλειδί της ομάδας (χωρίς κλειδί η εφαρμογή μένει στο τοπικό σενάριο) |
| `services.weatherProvider` | `meteo` (MeteoSub Pro) ή `hnms` (ΕΜΥ)· αλλάζει και από την οθόνη «Υπηρεσίες» |
| `services.timeoutSeconds`, `services.maxAttempts` | αναμονή ανά κλήση και προσπάθειες για σφάλματα που αξίζει να ξαναδοκιμαστούν |
| `rules.agencyHoldMinutes` | διάρκεια δέσμευσης πρακτορείου (προεπιλογή 60) |

Ο client βρίσκεται μέσα στο project (`lib-repo/`), οπότε το Maven τον βρίσκει χωρίς εγκατάσταση.
Με τον διακομιστή: Διαχειριστής → «Υπηρεσίες» → «Ανανέωση από την υπηρεσία» (σενάριο και D+0), «Νέα εκτέλεση από την αρχή», και μετά «Προσομοίωση».

## Χρήση του GUI
1. Σύνδεση ως πελάτης (π.χ. `maria` / `demo123`, ή πελάτης του παλιού προγράμματος `p00001` / `tuc2026`) ή ως διαχειριστής (`admin` / `admin123`). Νέος πελάτης: «Εγγραφή».
2. **Πελάτης**: Δρομολόγια (αναζήτηση) → στοιχεία επιβατών/οχημάτων και θέσεις → «Δέσμευση» (60′) → σύνοψη τιμής και κωδικός προσφοράς → πληρωμή → εισιτήρια. Από «Οι κρατήσεις μου»: check-in, ακύρωση με εκτίμηση επιστροφής, αλλαγή ημερομηνίας. Ειδοποιήσεις και προφίλ με μεθόδους πληρωμής.
3. **Διαχειριστής**: πρόγραμμα και πρότυπα δρομολογίων, καθυστέρηση/ακύρωση, παρακολούθηση πρακτορείων/αιτημάτων/συναλλαγών, πολιτικές (Strategy), προσομοίωση, εξωτερικές υπηρεσίες (πάροχος καιρού, σενάριο, νέα εκτέλεση, μηνύματα προς την Agency Service).
4. Το **«← Πίσω»** (πάνω αριστερά) γυρίζει στην προηγούμενη οθόνη. Μετά από ολοκληρωμένη αγορά το ιστορικό σβήνει, ώστε να μη γυρίσετε σε πληρωμή που έχει ήδη γίνει.
5. Το κουμπί **«+1 ώρα»** (πάνω δεξιά, και στην οθόνη Προσομοίωση) τρέχει ένα ωριαίο βήμα. Η ώρα που φαίνεται είναι η τελευταία ώρα που έχει επεξεργαστεί.

Δοκιμαστικές κάρτες: η κάρτα της `katerina` απορρίπτεται σκόπιμα. Νέα κάρτα πρέπει να περνά τον έλεγχο Luhn (π.χ. `4242 4242 4242 4242`).

## Δεδομένα
- `data/legacy/` — τα επίσημα δεδομένα του παλιού προγράμματος (TUCRES v2.3, από τον διακομιστή του μαθήματος).
- `data/seed/` — δεδομένα επίδειξης, στο Git, **δεν αλλάζουν ποτέ από την εφαρμογή**. Τα παράγει ο `DemoDataGenerator`: εισαγωγή του `data/legacy` + λογαριασμοί και κρατήσεις επίδειξης. Οι ασυνέπειες του παλιού προγράμματος γράφονται στο `docs/import-report.txt`.
- `data/runtime/` — φάκελος εργασίας. Δημιουργείται από το seed στην πρώτη εκκίνηση ή με `--reset`. Δεν ανεβαίνει στο Git.
- `data/scenarios/` — το τοπικό σενάριο στις ίδιες μορφές με τον διακομιστή (`offline-scenario.json`: αιτήματα, δελτία, σκόπιμες βλάβες) και οι πάροχοι πληρωμών (`payments.json`).

Περιεχόμενο seed: 5 λιμάνια, 4 πλοία με 1.270 αριθμημένες θέσεις και καμπίνες, 4 γραμμές, 16 πρότυπα με τιμές ανά εποχή (1.888 αναχωρήσεις, 11/2026–12/2027), 3 πρακτορεία (AEGH, MINT, KYDT), 150 πελάτες του παλιού προγράμματος, 6 πελάτες επίδειξης και 4 πληρωμένες κρατήσεις. Η προσομοίωση είναι ενημερωμένη έως 30/11/2026 23:00· το πρώτο βήμα επεξεργάζεται την 1/12/2026 00:00 (ημέρα D+0).

Λογαριασμοί: πελάτες επίδειξης `maria`, `giorgos`, `eleni`, `nikos`, `katerina`, `dimitris` με κωδικό `demo123`· πελάτες του παλιού προγράμματος `p00001`–`p00150` με κωδικό `tuc2026`· διαχειριστής `admin` / `admin123`.

## Δομή πακέτων (`gr.tuc.tuclines`)
| Πακέτο | Περιεχόμενο |
| --- | --- |
| `model` | Οντότητες της Φάσης ΙΙ, καταστάσεις με επιτρεπτές μεταβάσεις |
| `dao`, `dao.json` | Interfaces DAO και υλοποίηση JSON (`JsonDataStore`: Singleton) |
| `service` | Business logic ανά περίπτωση χρήσης |
| `booking` | `BookingBuilder` (Builder), `SeatAllocator` |
| `validation` | Αλυσίδα ελέγχων αιτημάτων (Chain of Responsibility) |
| `pricing` | Τιμολόγηση, κωδικοί προσφοράς (Chain of Responsibility) |
| `policy` | Πολιτικές επιστροφών, καιρού, προτεραιότητας (Strategy), `PolicyRegistry` |
| `external` | Adapters πάνω στον client του μαθήματος (MeteoSub, ΕΜΥ, Agency Service), `AgencyOutbox`, επαναλήψεις, παράθυρα χρόνου, `OfflineMockServer`· πληρωμές + `PaymentGatewayFactory` (Factory) |
| `importer` | Εισαγωγή του παλιού προγράμματος: `TucresFile`, `LegacyImporter`, `ImportReport` |
| `tools` | `MockDump`: αποθηκεύει τα δεδομένα του διακομιστή για έλεγχο · `HoldGapReport`: διαστήματα RESERVE → ISSUE των πρακτορείων |
| `notification` | Ειδοποιήσεις (Bridge + Factory), `PassengerNotifier` (Observer) |
| `event` | `EventBus` (Observer) και γεγονότα |
| `simulation` | `SimulationClock` (Singleton), `SimulationEngine` (8 βήματα/ώρα) |
| `app` | `Main`, `AppContext` (σύνδεση στρωμάτων), `DemoDataGenerator` |
| `controller` | Controllers του MVC: `AppController`, `BookingFlowController`, `MyBookingsController`, `AdminController`, `SimulationController`, `ServicesController`, `Session` |
| `view` | Οθόνες Swing (`view.customer`, `view.admin`), `MainFrame`, `NavBar`, `UiKit` |

## Πρόοδος
- [x] Στάδιο 1 — οντότητες, DAO/JSON, πρότυπα δρομολογίων (Prototype), δεδομένα επίδειξης
- [x] Στάδιο 2 — services, μοτίβα, εξωτερικές υπηρεσίες (προσομοίωση), μηχανή προσομοίωσης, σενάριο επίδειξης
- [x] Στάδιο 3 — Swing GUI (MVC), 10 οθόνες πελάτη και 4 διαχειριστή
- [x] Στάδιο 4 — υπηρεσίες του μαθήματος, εισαγωγή επίσημων δεδομένων
- [x] Αναφορά Φάσης ΙΙΙ (docs/TUC_LINES_fasi_III.docx)
