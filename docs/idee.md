# Idee da fare dopo

L'interesse principale è il **rendering dei liquidi**: il tracker viene dopo.

## Quantità libere
- Fatto in 0.1.2: bottiglie parziali in percentuale, storico di ogni bevuta `(ml, ora)` e streak.
- Da fare: aggiungere il liquido a ogni voce dello storico. Se diventa pesante, passare a Room.

## Altri liquidi, ognuno con la sua resa
| Liquido | Aspetto |
|---|---|
| Acqua | com'è ora: limpida, caustiche |
| Acqua frizzante | come l'acqua, con molte bollicine che salgono veloci |
| Tè | ambrato, traslucido, bollicine leggere |
| Caffè | marrone scuro, opaco, crema nocciola in superficie che si rompe scuotendo |
| Cola | color cola, molto frizzante, schiuma che sale quando la versi o scuoti |
| Bibita tipo Sprite | quasi acqua, leggermente verde-gialla, frizzante |

Tecnicamente: un "materiale" (colori, opacità, caustiche, bollicine, schiuma, viscosità) passato allo shader come parametri.

## Vista combinata
Nella stessa schermata tutti i liquidi del giorno, **a strati che non si mescolano** (come acqua e olio): ogni strato ha il suo volume, con il confine che ondeggia più lentamente del pelo libero. Il calcolo del volume costante già esistente si applica alle somme cumulative degli strati.

Da decidere: aggiungere in futuro un'opzione "mescola" che fa un colore unico.

## Sensazioni
- In piedi: vista di lato con la superficie di scorcio. Sul tavolo: vista dall'alto. Già presente, da affinare.
- Vibrazione quando l'acqua sbatte, suono dello sgocciolio.
- Gocce e condensa diverse per bevande fredde; vapore per quelle calde.

## Bottiglie e bicchiere illustrati (richiesta del 2026-12-16)
- Render o disegni (3D fissi, 3D che ruotano, oppure 2D: da decidere) nello stile dell'app per bottiglie da 2 L, 1,5 L, 1 L, 500 ml, 330 ml e per il bicchiere.
- Quando si sceglie con lo slider quanta bottiglia si è bevuta, la bottiglia disegnata si riempie di conseguenza.

## Ancora da fare tra quelle segnate
- Suono dello sgocciolio.
- Temi di colore.
- Storico con grafici mensili (ora c'è il calendario).

## Lingue (richiesta del 2026-12-17)
- Aggiungere l'inglese nell'app e predisporre altre lingue, se gli utenti le chiedono.
- Come: spostare tutti i testi da Compose, widget e notifiche in `res/values/strings.xml` (italiano) e `values-en/`; usare i plurali per "bicchieri" e "giorni"; date e numeri con la lingua del telefono.

## Unità di misura (richiesta del 2026-12-17)
- Oltre a ml e litri, le unità degli altri paesi: fluid ounce US e imperiali (UK), eventualmente cups.
- Come: lo storico resta in ml; si converte solo quando si mostra o si inserisce. Bottiglie e passi vanno ripensati per unità (es. 16,9 fl oz invece di 500 ml).

## Widget più bello (richiesta del 2026-12-17)
- Un recipiente diverso secondo la grandezza del widget: bicchiere, bottiglia da 1 L, 1,5 L, 2 L, borraccia grande, boccione dell'acqua con il bicchiere di plastica.
- Il livello nel recipiente segue quanto si è bevuto; quando si tocca "+" succede qualcosa (un passaggio tra due o tre immagini).
- Animazione continua: un widget Android non può ridisegnarsi a ciclo continuo in modo sensato. Si può avere una breve animazione a fotogrammi (`ViewFlipper`), da valutare per il consumo.

## Recipienti (dal 2026-12-17)
- Fatti in 0.1.7: bicchiere e bottiglie 3D, widget a recipienti.
- Da parte: la lattina (già nello shader del design), per quando ci saranno altre bevande.
- Più avanti, se si vuole: una vista con il recipiente a tutto schermo al posto dell'acqua.

## Decisioni del 2026-12-19
- La vista "recipiente a tutto schermo" in 3D non si fa: farebbe laggare troppo.
- Il recipiente usato in ogni bevuta ora si salva (serve al bottone dell'ultima bottiglia e al dettaglio del giorno).
- Ancora da fare: riordino delle Opzioni, lattina e altre bevande (per ultime), Wrapped (per ultimo).

