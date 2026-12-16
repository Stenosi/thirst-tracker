# Thirst Tracker

App Android nativa (Kotlin) che conta quanto si beve; lo schermo è pieno d'acqua che reagisce ai sensori.
Priorità: resa semi 3D dei liquidi e prestazioni, poi il tracker.

- Specifica: `docs/progetto-app-acqua.md` · Idee future: `docs/idee.md`
- Con l'utente si parla in italiano.

## Comandi
```bash
./gradlew testReleaseUnitTest assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```
Serve JDK 17+ e Android SDK 36.

## Struttura (`app/src/main/java/com/stenosi/thirsttracker`)
- `water/` simulazione (`WaterSimulation`, `LevelSolver`, `RippleField`, `Particles`) e grafica OpenGL ES 3 (`WaterRenderer`, `Shaders`, `WaterView`)
- `sensors/` `TiltProvider`
- `domain/`, `data/` registro giornaliero e DataStore
- `ui/` Compose

## Regole
- La simulazione (`water/` tranne renderer, view) non dipende da Android: si testa sulla JVM.
- `WaterSimulation.surfaceOffset` e le formule `slosh` nello shader devono restare uguali.
- Lavoro per frame senza allocazioni inutili; la superficie OpenGL è limitata a 900 px di larghezza.
- Nei comandi di ricerca mettere i pattern tra virgolette: `--include="*.kt"`.

## Rilasci
Ogni push su `main` o `claude/**` che tocca l'app fa partire `.github/workflows/release.yml`, che pubblica una GitHub Release con l'APK firmato (versione `0.1.<numero run>`).
La chiave di firma sta nei secret del repository (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`), mai nel codice.
