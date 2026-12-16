# App contabicchieri con acqua "fisica" – documento di avvio progetto

> Da caricare come contesto nella prima chat del progetto.

## 1. Idea
Un'app Android che conta i bicchieri d'acqua bevuti. Lo schermo è il contenitore: il livello dell'acqua indica quanto si è bevuto e l'acqua si muove fisicamente in base a come si inclina o si scuote il telefono. Resa **semi 3D** realistica.

## 2. Priorità
1. **Prototipo web**: per vedere come viene l'effetto e regolare la fisica.
2. **App nativa Android** (Kotlin): obiettivo principale.
3. **Più avanti, se fattibili**: widget Home e live wallpaper.

## 3. Funzionalità (MVP)
- Pulsante **+** (aggiungi bicchiere) e **annulla**.
- Obiettivo giornaliero, default 8 bicchieri, modificabile.
- Capacità del bicchiere, default 250 ml, modificabile.
- Testo: "3 di 8" e millilitri totali.
- Azzeramento automatico al cambio di giorno (ora locale).
- Il livello sale con un'animazione e uno spruzzo.
- Stato di obiettivo raggiunto (piccolo effetto celebrativo).
- Tutto offline, nessun account.

**Dopo l'MVP:** storico settimanale/mensile, promemoria, vibrazione, temi, suoni, widget, live wallpaper.

## 4. L'acqua

### 4.1 Comportamento
- La superficie resta perpendicolare alla gravità, con inerzia e un po' di oscillazione.
- Scuotendo il telefono si formano onde che poi si smorzano.
- Il volume visibile resta costante mentre si inclina.
- Funziona in modo sensato anche con telefono in piano, capovolto o in orizzontale.

### 4.2 Modello fisico (semplice, non fluidodinamica)
- **Inclinazione:** angolo ricavato dal vettore gravità, seguito da un oscillatore smorzato (molla + attrito).
- **Onde:** fila di 60–120 punti collegati da molle, con propagazione ai vicini.
- **Impulsi:** l'accelerazione lineare e la rotazione iniettano energia nelle molle.
- **Volume costante:** si taglia il rettangolo dello schermo con la retta del pelo dell'acqua e si cerca (ricerca binaria) la sua distanza dal centro che dà l'area voluta.
- **Telefono in piano:** la proiezione della gravità sullo schermo è quasi nulla, quindi si mantiene l'ultimo angolo valido invece di seguire il rumore.

Scartata per ora la simulazione a particelle (FLIP/SPH): più realistica, ma più costosa in batteria e sviluppo.

### 4.3 Resa semi 3D
- Due o tre strati di onde sfalsati (parallasse).
- Gradiente di profondità.
- Bordo di superficie con riflesso luminoso e menisco.
- Leggera rifrazione e caustiche.
- Bollicine e gocce dello spruzzo.

## 5. Prototipo web
- Un solo file `index.html`, senza librerie all'inizio (Canvas 2D, poi eventualmente WebGL).
- Sensori: `DeviceMotionEvent` (`accelerationIncludingGravity`) e `DeviceOrientationEvent`.
- Serve **HTTPS** per i sensori: per provarlo sul telefono usare un hosting statico (es. Cloudflare Pages o GitHub Pages).
- Su desktop: fallback con mouse per simulare l'inclinazione.
- Pannello di regolazione: rigidità, smorzamento, numero di punti, ampiezza degli impulsi.

**Il prototipo è riuscito se:** l'acqua segue l'inclinazione in modo credibile, non "trema" da fermo, resta fluida e l'effetto piace. I parametri trovati si annotano qui.

## 6. App Android nativa

### 6.1 Stack proposto
| Ambito | Scelta |
|---|---|
| Linguaggio | Kotlin |
| UI | Jetpack Compose |
| Sensori | `SensorManager`: `TYPE_GRAVITY`, `TYPE_LINEAR_ACCELERATION`, `TYPE_GYROSCOPE` |
| Grafica | Canvas di Compose + shader AGSL (`RuntimeShader`, Android 13+) |
| Fallback | Gradienti su Canvas per versioni precedenti |
| Dati | DataStore per impostazioni; Room quando arriva lo storico |
| Architettura | MVVM con `StateFlow` |
| Widget (dopo) | Jetpack Glance |
| Wallpaper (dopo) | `WallpaperService` |

### 6.2 Struttura indicativa
```
app/
  data/        DrinkRepository, preferenze
  domain/      logica giornaliera e obiettivo
  sensors/     TiltProvider
  water/       WaterSimulation (Kotlin puro), WaterRenderer
  ui/          schermata principale, impostazioni
```

**Regola importante:** `WaterSimulation` non deve dipendere da Compose o da Android, così si testa da sola e si riusa nel live wallpaper.

### 6.3 Prestazioni e batteria
- Obiettivo 60 fps con passo di simulazione fisso.
- Sensori e animazione attivi solo con la schermata visibile.
- Ridurre il lavoro quando l'acqua è ferma.
- Rispettare l'impostazione di sistema che riduce le animazioni.

## 7. Roadmap
- [ ] **F0** Prototipo web: livello + inclinazione
- [ ] **F1** Prototipo web: onde, spruzzi, resa semi 3D
- [ ] **F2** Progetto Android: contatore e persistenza
- [ ] **F3** Porting della simulazione e sensori
- [ ] **F4** Shader e rifiniture, test su dispositivo reale
- [ ] **F5** (opzionale) Widget Glance
- [ ] **F6** (opzionale) Live wallpaper

## 8. Limiti noti
- Un widget Android non può leggere i sensori in continuo né animare l'acqua: mostra il livello e apre l'app.
- Il live wallpaper può farlo, ma va curato il consumo di batteria.
- L'emulatore non basta per giudicare l'effetto: serve un telefono vero.

## 9. Decisioni aperte
- Nome e stile dell'app.
- Versione minima di Android (dipende dal telefono di riferimento).
- Contenitore: tutto lo schermo o un bicchiere disegnato.
- Promemoria nell'MVP o dopo.

## 10. Come lavorare in questa chat
- Si procede una fase alla volta, partendo da **F0**.
- Quando proponi modifiche al codice, riporta prima e dopo di ogni snippet (modificato, aggiunto o rimosso) e indica sempre il file.
- Nei comandi usa le virgolette nei pattern, es. `--include="*.kt"`.

**Primo messaggio suggerito:** "Partiamo da F0: creami il prototipo web con acqua che segue l'inclinazione."

---

## 12. Aggiornamenti dopo l'avvio
- **Niente prototipo web:** si parte direttamente dall'app nativa (F0 e F1 saltate).
- **Grafica:** OpenGL ES 3.0 con shader, al posto di Canvas + AGSL. Stesso effetto su Android 7+ (non solo 13+), un solo percorso di codice e riutilizzabile nel live wallpaper.
- **Versioni:** `minSdk 24`, `targetSdk 36` (telefono di riferimento: Android 16).
- **Contenitore:** tutto lo schermo.
- **Obiettivo:** in bicchieri oppure in millilitri (passi di 100).
- **Fatti in 0.1.4:** promemoria, widget (senza Glance, con RemoteViews), live wallpaper.
- **Rete:** l'app resta offline; va in rete solo quando si tocca "Cerca aggiornamenti" (GitHub Releases).
- Le idee nuove (altri liquidi, bottiglie parziali) sono in [idee.md](idee.md).
