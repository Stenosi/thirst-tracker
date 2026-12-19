# Thirst Tracker

App Android nativa (Kotlin) che conta quanto si beve; lo schermo è pieno d'acqua che reagisce ai sensori.
Priorità: resa semi 3D dei liquidi e prestazioni, poi il tracker.

- Specifica: `docs/progetto-app-acqua.md` · Idee future: `docs/idee.md`
- Con l'utente si parla in italiano.

## README e rilasci
- `README.md` è la vetrina pubblica dell'app (in italiano, per chi la usa). **Ogni modifica che finisce in una release va riportata in tutti e due i README** (`README.md` italiano e `README.en.md` inglese): nella sezione "Novità" sempre, e in "Cosa fa", "Installazione", "Privacy" o nelle immagini (`docs/screenshots/`) quando cambiano. Anche le modifiche piccole.

## Lingue
- I testi stanno in `res/values/strings.xml` (inglese, predefinito) e `res/values-it/strings.xml` (italiano). **Ogni testo nuovo o modificato va aggiornato in tutte le lingue supportate**; un test (`everyLanguageHasTheSameTexts`) controlla che chiavi e segnaposto coincidano. Niente testi scritti direttamente nel codice.
- La lingua si sceglie nelle Opzioni e si legge con `Language.wrap(context)`; numeri e date usano quella lingua. Le quantità passano da `UnitSystem` (lo storico resta sempre in ml).

## Regole dell'interfaccia
- Gli slider scattano sempre sugli step (`steps`, con il valore già arrotondato): mai un cursore che si ferma a metà.
- Le opzioni si salvano appena cambiano: niente tasto "Salva".
- I + e − tenuti premuti ripetono, a una velocità che permette di fermarsi sul numero voluto.

## Comandi
```bash
./gradlew testReleaseUnitTest assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```
Serve JDK 17+ e Android SDK 36.

## Struttura (`app/src/main/java/com/stenosi/thirsttracker`)
- `water/` simulazione (`WaterSimulation`, `LevelSolver`, `RippleField`, `Particles`) e grafica OpenGL ES 3 (`WaterRenderer`, `Shaders`, `WaterView`)
- `sensors/` `TiltProvider`
- `domain/`, `data/` storico, streak e DataStore
- `ui/` Compose
- `containers/` recipienti 3D: `ContainerShader` (GLSL portato dal design approvato) e `ContainerRenderer`, che li disegna fuori schermo in immagini da riusare (mai a ogni fotogramma).

## Regole
- La simulazione (`water/` tranne renderer, view, `GlassPass`) non dipende da Android: si testa sulla JVM.
- Acqua: `Surge` (acque basse non lineari), `RippleField` (increspature), `SplashFluid` (pezzi che si staccano).
- Liquid Glass nostro, senza librerie: lo disegna `GlassPass` rifrangendo la scena; in Compose si usa `GlassButton`/`liquidGlass`. Dentro i pannelli niente vetro su vetro: `FillButton`.
- `WaterSimulation.surfaceOffset` e la somma `surge + ripple` nello shader devono restare uguali.
- Onde e tocchi non cambiano mai il volume (`Surge` lo conserva, `RippleField` toglie la media): il livello dipende solo da quanto si è bevuto.
- A zero lo schermo è asciutto, all'obiettivo è tutto pieno (`WaterSimulation.fillFor`).
- Lavoro per frame senza allocazioni inutili; la superficie OpenGL è limitata a 900 px di larghezza.
- Nei comandi di ricerca mettere i pattern tra virgolette: `--include="*.kt"`.

## Rilasci
Finché il repository non ha una chiave di firma nei secret, le Release si pubblicano dal PC di sviluppo (firma: keystore di debug di quel PC, quindi gli aggiornamenti si installano sopra solo se compilati lì):
```bash
BUILD_NUMBER=<n+1> ./gradlew testReleaseUnitTest assembleRelease
cp app/build/outputs/apk/release/app-release.apk thirst-tracker-0.1.<n+1>.apk
gh release create v0.1.<n+1> thirst-tracker-0.1.<n+1>.apk --target <commit> --latest --notes "..."
```
`<n>` è il numero dell'ultima release. La chiave definitiva è sul PC di sviluppo, fuori dal repository, in `~/.android/thirst-tracker/` (`release.jks` e `keystore.properties`): si usa passando `KEYSTORE_FILE`, `KEYSTORE_PASSWORD` e `KEY_ALIAS` a Gradle. Non va mai nel repository né nei secret senza che l'utente lo chieda. Finché non si passa a quella, le release restano firmate con la chiave di debug. La CI (`.github/workflows/release.yml`) compila e testa a ogni push; pubblica da sola solo se esistono i secret `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (versioni da 0.1.101 in su; il passaggio alla nuova chiave richiede di disinstallare una volta l'app).
