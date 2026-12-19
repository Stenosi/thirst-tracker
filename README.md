# Thirst Tracker 💧

<p align="center">
  <a href="README.md"><img src="https://img.shields.io/badge/Italiano-0b7fc1?style=for-the-badge" alt="Italiano"></a>
  <a href="README.en.md"><img src="https://img.shields.io/badge/English-555555?style=for-the-badge" alt="English"></a>
</p>

**L'app che ti ricorda di bere, con l'acqua vera sullo schermo.**

Ogni bicchiere che registri cade dall'alto e alza il livello. Inclina il telefono e l'acqua resta in piano, scuotilo e sbatte contro i bordi staccandosi in pezzi, appoggialo sul tavolo e la guardi dall'alto. Quando raggiungi l'obiettivo, lo schermo è pieno.

<p align="center">
  <img src="docs/screenshots/principale.jpg" width="24%" alt="Schermata principale">
  <img src="docs/screenshots/inclinato.jpg" width="24%" alt="L'acqua resta in piano quando inclini il telefono">
  <img src="docs/screenshots/sul-tavolo.jpg" width="24%" alt="Vista dall'alto con il telefono sul tavolo">
  <img src="docs/screenshots/aggiungi.jpg" width="24%" alt="Aggiungere una bottiglia">
  <img src="docs/screenshots/widget.jpg" width="24%" alt="Il widget con le bottiglie">
</p>

## Cosa fa

**L'acqua**
- Fisica in tempo reale: onde, ondate che rimbalzano sulle pareti, schizzi che si staccano e si ricompongono.
- Segue accelerometro e giroscopio. Vista di lato quando il telefono è in piedi, dall'alto quando è appoggiato.
- Toccala per fare onde e bollicine. Il livello cambia solo quando bevi.
- Schermo asciutto a zero, completamente pieno all'obiettivo.

**Il diario**
- Aggiungi un bicchiere con un tocco, oppure una bottiglia da 500 ml, 1, 1,5 o 2 L: un quarto, metà, tre quarti o tutta.
- Bicchiere e bottiglie in 3D, in proporzione tra loro: il bicchiere sul bottone si svuota mentre l'acqua cade (si possono spegnere nelle Opzioni).
- Più bevi, più gocce cadono.
- Obiettivo in bicchieri o in quantità, con unità metriche (ml, litri) o anglosassoni (once e galloni USA o UK).
- Streak dei giorni di fila, record, calendario del mese e storico giorno per giorno: toccando un giorno vedi cosa hai bevuto e a che ora.
- Esporta lo storico in un file e importalo su un altro telefono o dopo una reinstallazione.
- Annulla l'ultima bevuta se hai sbagliato; tieni premuto per toglierne più di una.

**Intorno all'app**
- Promemoria ogni 1, 2 o 3 ore, solo di giorno e solo finché manca qualcosa.
- Widget per la schermata Home che mostra quanto hai bevuto in bicchieri e bottiglie veri, scelti in base alla grandezza del widget. In alto a sinistra compare una piccola bottiglia, la più grande che sta nel tuo obiettivo, quando l'hai già finita (con ×N se più volte), e una spunta quando l'obiettivo è raggiunto; al centro ricomincia il resto. Toccandolo si apre l'app.
- L'acqua di oggi come sfondo animato del telefono: si muove solo quando la vedi.
- App in italiano e in inglese, con la lingua del telefono come predefinita e una scelta nelle Opzioni.
- Interfaccia in "liquid glass": bottoni e pannelli di vetro che deformano l'acqua dietro.
- Dopo qualche secondo i comandi sfumano e resta solo l'acqua.

**Come vuoi tu** (nelle Opzioni): lingua e unità di misura; fluidità Risparmio (30 fps), Bilanciata (60 fps) o Massima (la frequenza del tuo schermo, fino a 120 Hz e oltre); vista automatica, sempre in piedi o sempre dall'alto; sensori di movimento accesi o spenti (in Risparmio restano spenti e l'acqua sta dritta e ferma); vibrazione; comandi che si nascondono o restano.

## Installazione

Serve un telefono con **Android 7 o successivo**.

1. Apri dal telefono la pagina dell'[ultima versione](https://github.com/Stenosi/thirst-tracker/releases/latest).
2. Scarica il file `.apk` e aprilo.
3. Consenti l'installazione quando Android lo chiede.

**Aggiornamenti:** in Opzioni tocca "Cerca aggiornamenti". La nuova versione si installa sopra la vecchia e i tuoi dati restano.

## Privacy

Nessun account, nessuna pubblicità, nessun tracciamento. Quello che registri resta sul telefono (a meno che tu non esporti il file) (ed entra nel backup di Android, se lo usi). L'app si collega a Internet solo quando tocchi "Cerca aggiornamenti", e solo a GitHub.

## Novità

### 0.1.9
- Widget: la bottiglia piccola in alto a sinistra è quella più vicina al tuo obiettivo (per difetto) e compare una spunta quando lo raggiungi.

### 0.1.8
- App anche in inglese, con scelta della lingua nelle Opzioni (predefinita: quella del telefono).
- Unità di misura: ml e litri, once e galloni USA, once e galloni UK.
- Toccando un giorno nel calendario vedi le bevute di quel giorno.
- Esporta e importa i dati.
- In fluidità Risparmio i sensori restano spenti e l'acqua sta dritta e ferma. Col telefono in risparmio energetico l'app va in Risparmio; se scegli un'altra fluidità, la tua scelta resta finché il telefono non esce dal risparmio.
- Widget: oltre i 2 litri compare una piccola bottiglia da 2 L già finita, con il conto.

### 0.1.7
- Recipienti 3D: bicchiere sul bottone che si svuota, quattro bottiglie nel pannello (via la 330 ml), opzione per spegnerli.
- Widget nuovo: mostra l'acqua bevuta nei recipienti e apre l'app.
- Col telefono in risparmio energetico l'app entra in fluidità Risparmio; puoi cambiarla per quella volta.
- Lo storico ricorda con quale recipiente hai bevuto.

### 0.1.6
- Nuova opzione "Fluidità": Risparmio, Bilanciata (predefinita) o Massima.

### 0.1.5
- Tieni premuto "Annulla" per svuotare in fretta.
- Sfondo animato: lavora solo quando è in vista, a 30 fotogrammi al secondo, fermo nelle app recenti e col risparmio energetico; reagisce con più delicatezza allo scorrimento.
- App limitata a 60 fotogrammi al secondo, per consumare meno.
- Goccia dell'icona un po' più piccola.
- README anche in inglese.

### 0.1.4
- I comandi sfumano da soli e tornano al primo tocco.
- Obiettivo in bicchieri o in millilitri; le opzioni si salvano da sole.
- Bottiglie a quarti, con gocce in proporzione alla quantità.
- Nuova disposizione dei comandi e Opzioni complete.
- Promemoria, widget, sfondo animato, calendario del mese, vibrazione quando l'onda sbatte.
- Pannelli più rapidi.

### 0.1.3
- Ondate che corrono ai lati, schizzi che si staccano, svuotamento fluido.
- Interfaccia in liquid glass e pannelli trascinabili.

### 0.1.2
- Il livello sale con le gocce; schermo vuoto a zero e pieno all'obiettivo.
- Storico, streak, aggiornamento dall'app.

### 0.1.1
- Prima versione.

## In arrivo
Altri liquidi (tè, caffè con la crema, cola, frizzante), ognuno con il suo aspetto, e altri recipienti. Vedi le [idee](docs/idee.md).

## Per chi sviluppa
Kotlin, Jetpack Compose e OpenGL ES 3, senza librerie grafiche esterne.

```bash
./gradlew testReleaseUnitTest assembleRelease
```

Serve JDK 17 o successivo e Android SDK 36. Struttura e regole del progetto sono in [CLAUDE.md](CLAUDE.md), la specifica in [docs](docs/progetto-app-acqua.md).
