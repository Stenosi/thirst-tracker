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

