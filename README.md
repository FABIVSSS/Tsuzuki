# Tsuzuki

Un'app Android open source, veloce e minimale per tenere traccia **esclusivamente di Manga, Manhwa e Manhua** — costruita in **Kotlin + Jetpack Compose + Material 3 1.5.0**, con **Binge Mode** gratuita e sincronizzazione **AniList**.

![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Material 3](https://img.shields.io/badge/Material%203-1.5.0-FF7A59?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)

---

## Funzionalità principali

- **Da Leggere (stile MangaTime):** lista pulita con copertina, titolo a pillola, prossimo capitolo + capitoli rimanenti (`+N`), streak giornaliera ðŸ”¥ e conteggio giornaliero/settimanale.
- **1-Tap `+1` con Annulla & Feedback Aptico:** tocca `âœ“` per segnare subito un capitolo letto.
- **Binge Mode (100% gratis):** tocca `⚡` (o tieni premuto `✓`) per segnare più capitoli insieme:
  - Pulsanti rapidi (`+1`, `+5`, `+10`, `+25`, `+50`, `Ultimo`)
  - Slider e inserimento numerico diretto
  - **Griglia interattiva dei capitoli:** tocca un capitolo qualsiasi per segnare tutti i precedenti come letti in un solo tap.
- **Esplora solo Manga / Manhwa / Manhua (AniList + MangaUpdates):** ricerca unificata su AniList e MangaUpdates (per trovare anche webcomic OEL, manhwa nuovissimi e manhua non presenti su AniList), filtri per origine (*In tendenza*, *Manhwa*, *Manga*, *Manhua*) e generi.
- **Capitoli e stati aggiornati da MangaUpdates:** arricchimento automatico dell'ultimo capitolo disponibile e dello stato di pubblicazione (*In corso*, *Completato*, *In pausa*, *Cancellato*) per tutte le serie, con aggiornamento singolo dalla scheda, pulsante massivo manuale e **aggiornamento automatico giornaliero** (configurabile tra *Ogni giorno*, *Ogni 3 giorni*, *Settimanale*, *Disattivato*) via WorkManager.
- **Cronologia & Statistiche:** streak, capitoli totali, distribuzione libreria e storico delle sessioni di lettura.
- **Libreria completa con ordinamento e filtri avanzati:** 5 stati (*In lettura*, *Da iniziare*, *Completati*, *In pausa*, *Abbandonati*), pannello *Filtra e ordina* con 7 criteri di ordinamento (*Ultima lettura*, *Progresso %*, *Capitoli mancanti*, *Capitoli letti*, *Titolo*, *Voto personale*, *Media voti*, crescente/decrescente) e filtri per stato pubblicazione, origine e capitoli da leggere.
- **Integrazione AniList:**
  - **Import rapido:** inserisci il tuo username AniList pubblico per importare subito la lista.
  - **Sync bidirezionale (OAuth):** ogni capitolo, stato o voto aggiornato in Tsuzuki si sincronizza automaticamente con AniList.
- **Temi Material 3:** AMOLED Scuro, Material You Dinamico e Chiaro.
- **Auto-Updater integrato da GitHub:** controlla automaticamente le nuove release su GitHub, scarica l'APK in-app con barra di avanzamento e avvia l'installazione in un tap.

---

## Installazione

Scarica l'ultimo APK firmato dalla sezione [**Releases**](https://github.com/FABIVSSS/Tsuzuki/releases/latest) e installalo sul tuo dispositivo Android (Android 8.0+).

---

## Collegare il proprio account AniList (Sync bidirezionale)

1. Apri l'app e tocca l'icona **Sync** in alto a destra (oppure **AniList** nella tab *Libreria*).
2. Per importare solo la lista, inserisci il tuo **Username AniList** e tocca **Importa da AniList**.
3. Per la **sincronizzazione bidirezionale**:
   - Tocca **Crea Client** (apre [anilist.co/settings/developer](https://anilist.co/settings/developer)) e imposta come **Redirect URL** `tsuzuki://auth`.
   - Incolla il **Client ID** nell'app e tocca **Accedi con AniList**.

---

## Compilare da sorgente

Requisiti: **JDK 17+**, **Android SDK (API 37.0)**, **Gradle 9.3.1+** (incluso tramite Gradle Wrapper).

```bash
git clone https://github.com/FABIVSSS/Tsuzuki.git
cd Tsuzuki
./gradlew assembleDebug
```

L'APK compilato si troverà in `app/build/outputs/apk/debug/app-debug.apk`.
