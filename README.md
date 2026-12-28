# MiatAA

[English](#english) · [Italiano](#italiano)

---

## English

OBD2 telemetry dashboard on Android Auto designed for **Mazda MX-5 ND / ND2**.

> **Language:** the app is currently available in **Italian** only.
> **Tested setup:** **Nexas Nexlink** adapter on an **Oppo smartphone with Android 13**. Also compatible with other standard **BLE** ELM327-based OBD2 adapters.

### Key features

- **Three layouts on Android Auto:**
  - **Top view** featuring the MX-5 ND silhouette, configurable engine parameters (oil, intake air, battery voltage, or other sensors), and wheel metrics (pressure, temperature, and speed).
  - **Values** with a customizable 1-to-6 tile grid and progress bars.
  - **Chart** with multi-trace plotting (up to 4 curves), customizable min/max range, and line styles.
- **Interactive phone preview:** edit sensors directly by tapping the preview, with an estimated max FPS readout.
- **Global per-sensor themes:** single solid color or 2-/3-band dynamic color with custom thresholds (optional auto-sync across all 4 wheels, remembered per category).
- **OBD2 BLE connection & diagnostics:**
  - Automatic reconnection when Android Auto opens and a reminder to unplug the adapter at the end of a session.
  - Configurable polling intervals across 3 classes (Fast, Medium, Slow) and PID verification against the car.
  - Real Android Auto display dimension detection and automatic logging of the last 5 sessions (view, copy, and export).
- **Units:** metric (`°C`, `bar`, `km/h`) and imperial (`°F`, `psi`, `mph`) support.
- **Connection simulation:** simulated data preview to configure layouts and colors away from the car.
- **In-app updates:** check and install new releases directly from GitHub.

### First installation

For Android Auto to show the app on the car display, **the first installation must be performed via [KingInstaller](https://github.com/fcaronte/KingInstaller)**:

1. Download the latest APK from [Releases](https://github.com/aikabox/MiatAA/releases).
2. Install the APK using **KingInstaller** (on Oppo/Realme/OnePlus devices, enable Oppo mode if needed).
3. In Android Auto Developer Settings, set *Application Mode* to **Developer** and enable **Unknown sources**.
4. Future updates can be installed directly inside the app via **Settings → Check for updates**.

---

## Italiano

[English](#english)

Dashboard di telemetria OBD2 su Android Auto pensata per **Mazda MX-5 ND / ND2**.

> **Lingua:** l'app è attualmente disponibile solo in **italiano**.
> **Configurazione testata:** adattatore **Nexas Nexlink** su smartphone **Oppo con Android 13**. Compatibile anche con altri adattatori OBD2 **BLE** standard basati su ELM327.

### Funzionalità principali

- **Tre layout su Android Auto:**
  - **Vista dall'alto** con sagoma MX-5 ND, parametri motore configurabili (olio, aria aspirata, tensione batteria o altri sensori) e metriche ruote (pressione, temperatura e velocità).
  - **Valori** con griglia personalizzabile da 1 a 6 riquadri e barre di progresso.
  - **Grafico** multi-traccia (fino a 4 curve) con scala min/max e stile linea personalizzabili.
- **Preview interattiva sul telefono:** modifica dei sensori direttamente toccando l'anteprima e indicazione degli FPS massimi stimati.
- **Temi globali per sensore:** colore unico fisso oppure colore dinamico a 2 o 3 fasce con soglie personalizzate (sincronizzazione automatica opzionale sulle 4 ruote, memorizzata per categoria).
- **Connessione OBD2 BLE e diagnostica:**
  - Riconnessione automatica all'apertura di Android Auto e promemoria per scollegare l'adattatore a fine sessione.
  - Frequenze di lettura configurabili su 3 classi (Rapidi, Medi, Lenti) e verifica dei PID supportati dall'auto.
  - Rilevamento delle dimensioni reali del display Android Auto e salvataggio automatico dei log delle ultime 5 sessioni (visualizzabili, copiabili ed esportabili).
- **Unità di misura:** supporto sistema metrico (`°C`, `bar`, `km/h`) e imperiale (`°F`, `psi`, `mph`).
- **Simulazione connessione:** anteprima con dati simulati per configurare layout e colori anche lontano dall'auto.
- **Aggiornamenti in-app:** controllo e installazione delle nuove release direttamente da GitHub.

### Prima installazione

Perché Android Auto riconosca l'app sul display dell'auto, **la prima installazione deve essere eseguita tramite [KingInstaller](https://github.com/fcaronte/KingInstaller)**:

1. Scarica l'ultimo APK dalla sezione [Releases](https://github.com/aikabox/MiatAA/releases).
2. Installa l'APK con **KingInstaller** (sui dispositivi Oppo/Realme/OnePlus attiva la modalità Oppo se necessario).
3. Nelle Opzioni Sviluppatore di Android Auto imposta *Modalità applicazione* su **Sviluppatore** e abilita **Origini sconosciute**.
4. I successivi aggiornamenti possono essere installati direttamente dall'app in **Impostazioni → Controlla aggiornamenti**.
