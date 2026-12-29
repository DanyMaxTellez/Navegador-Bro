# Navegador Bro (Bro Browser)

[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)](https://github.com/DanyMaxTellez/Navegador-Bro/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Package](https://img.shields.io/badge/Package-com.danymaxapps.navegadorbro-0EA5E9)](https://github.com/DanyMaxTellez/Navegador-Bro/releases)
[![APK Size](https://img.shields.io/badge/APK-~4.4%20MB-10B981)](https://github.com/DanyMaxTellez/Navegador-Bro/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-F59E0B)](LICENSE)

Lightweight (**~4.4 MB**), privacy-first Android **"Browser Launcher"** built with **Kotlin + Jetpack Compose** as part of the **Familia Bro** ecosystem (seamlessly integrated with **Launcher Bro**).

> **Languages / Idiomas / Langues:** **Español · English · Français** *(automatic system & Android 13+ per-app language support)*

> **Demo Video (v2.6.0):** [Watch the 36-second walkthrough (`screenshots/demo_v2_6.mp4`)](screenshots/demo_v2_6.mp4)

---

## Screenshots / Capturas

| Home Launcher (4×4 + Bro Pill) | Bro Pill Quick Actions | Bro Feed · Discover | Web Browsing & Custom Bar |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/01_home_launcher.jpg" width="200"/> | <img src="screenshots/02_bro_pill_expanded.jpg" width="200"/> | <img src="screenshots/14_bro_feed_discover.jpg" width="200"/> | <img src="screenshots/16_web_browsing.jpg" width="200"/> |

| Clean Web UI (GitHub) | Bro Feed · Seguidos | Alphabetical Web Drawer | Dynamic Categories |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/17_web_github.jpg" width="200"/> | <img src="screenshots/15_bro_feed_following.jpg" width="200"/> | <img src="screenshots/03_web_drawer.jpg" width="200"/> | <img src="screenshots/05_ai_category.jpg" width="200"/> |

| Bro AI Assistant | Bro AI Chat | Gemini Nano & Cloud + Memory | Stacked Tabs & Incognito |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/06_bro_ai_welcome.jpg" width="200"/> | <img src="screenshots/07_bro_ai_chat.jpg" width="200"/> | <img src="screenshots/08_bro_ai_settings.jpg" width="200"/> | <img src="screenshots/09_tabs_switcher.jpg" width="200"/> |

| Page Actions Menu | Media Sniffer (HLS) | ExoPlayer Preview & TV Cast | Multi-Thread Downloads |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/10_page_menu.jpg" width="200"/> | <img src="screenshots/11_media_sniffer.jpg" width="200"/> | <img src="screenshots/12_media_preview.jpg" width="200"/> | <img src="screenshots/13_downloads_multithread.jpg" width="200"/> |

---

## Key Features

- **Launcher Bro–Style Home Screen & Real Drag-and-Drop:**
  - Exact **Launcher Bro** Weather & Clock cards, customizable wallpaper, and an interactive **Bro Pill** above the Dock with live download/TTS indicators and 8 one-tap quick actions.
  - **4×4 Home Desktop Grid + Dock:** long-press and drag shortcuts directly from the A–Z Web Drawer onto any desktop slot or Dock slot, with a Launcher Bro–style floating menu (Rename, Remove from Home, Delete with confirmation).
  - Glass Dock with local bookmark/history suggestions, voice search, native Play Services **QR Scanner** (zero camera permissions), and 5 pinned shortcuts.
  - Swipe up on **desktop** → A–Z Web Drawer with cached favicons and dynamic categories.
  - Swipe up on **Dock / toolbar** → Stacked Recent Tabs switcher (Incognito left · counter center · `+` right · Android-style «Cerrar todo» pill).
  - Swipe left on **Home** → **Bro Feed** (natural launcher-left placement).
- **Bro Feed (Discover · Familia Bro):**
  - Vibrant **Launcher Bro–inspired cards** with pull-to-refresh, scrollable header, and floating back-to-top (`↑`) button.
  - **«Seguidos»** keyword-based tab (follow any keyword regardless of publisher) + **«No me interesa»** topic muting, both synced with **Bro AI** memory.
  - **«Resumen del día · Bro AI»** compact expandable card with one-tap copy, regenerate, and **«Preguntar a Bro AI»** chat continuation.
  - **Smart Voice Reading (TTS):** reads full cleaned news articles (cached offline, stripping links and clutter).
  - Standalone **`Bro Feed`** activity and `ContentProvider` (`content://com.danymaxapps.navegadorbro.feed/articles`) built for **Launcher Bro**.
- **Customizable Web Toolbar & Dedicated Settings:**
  - Clean symmetric bottom toolbar with a **customizable quick-action left button** (default: **Share**, or switch to **Bro AI**, **Downloads**, **Bro Feed**, **Reload**, or **Read Aloud TTS**).
  - Unified **Settings & Tools** screen with built-in **GitHub Releases Update Checker**.
- **Privacy & Web Shield:**
  - Updatable ABP/hosts AdBlock filter lists, cosmetic & YouTube ad scriptlets, URL tracking cleaner, HTTPS-Only mode, Anti-Redirect shield, and a **Standard Browser Mode** master toggle.
  - Isolated **Incognito Mode** and one-tap **Burn Session** with a persistent **«Conservar cuentas iniciadas»** toggle (ON by default).
- **1DM-Style Multi-Thread Download Manager + System Receiver:**
  - **Pre-Download Dialog:** rename files before downloading, view size, and auto-sort into categorized subfolders (`Videos`, `Imágenes`, `Música`, `Documentos`, `Comprimidos`, `APK`, `Otros`).
  - **External Download Receiver:** can intercept download links from other Android apps and browsers.
  - Foreground notification progress bar, per-thread progress bars, auto-retry with backoff, and **batch selection & deletion** (history-only or delete files from storage).
- **TV Cast (Chromecast & DLNA) + Media Sniffer + Reader Mode:**
  - **Cast to TV** via **Google Cast** (Chromecast / Google TV) and **UPnP/DLNA** (Sony Bravia / Smart TVs) with a full-screen TV remote control UI.
  - **Media Sniffer** with MP4 & HLS (`.m3u8`) video thumbnails and built-in Media3 ExoPlayer preview.
  - Clean dark **Reader Mode** with `A-`/`A+`, vector SVG controls, and **optimized TTS voice reading**.
- **Bro AI (Native Browser Tab · Dual Engine):**
  - **Gemini Nano (Offline / NPU)** via Android AICore (`ML Kit GenAI Prompt`) + **Gemini Cloud (SSE Streaming)** with Google Search Grounding, clickable links, encrypted API key storage, and **Bro AI Memory** directly inside Bro AI Settings (add news topics or personal notes in one tap).
- **Backup & Universal Import:** Full JSON backup/restore plus HTML & Chrome/Soul Browser bookmark import/export.

---

## Resumen (Español)

**Navegador Bro** (`com.danymaxapps.navegadorbro`) es un navegador Android ligero (~4.4 MB) diseñado como un **launcher web** dentro del ecosistema **Familia Bro**: ofrece escritorio con cuadrícula **4×4** y arrastrar y soltar real desde el cajón al escritorio y Dock, **Bro Pill** interactiva con accesos rápidos, widgets de clima y reloj idénticos a **Launcher Bro**, **Bro Feed** a la izquierda (noticias Discover con pestaña **Seguidos**, resumen diario con Bro AI y lectura por voz), botón personalizable en la barra inferior, **Escudo Web** (AdBlock, modo estándar, incógnito aislado y quemar sesión conservando cuentas), **gestor de descargas multi-hilo estilo 1DM** con cambio de nombre, carpetas por categoría y soporte como gestor externo, **envío a TV (Chromecast y DLNA con control remoto)**, comprobador de actualizaciones integrado, y **Bro AI** (**Gemini Nano offline** + **Gemini Nube** con memoria personal).

## Résumé (Français)

**Navigateur Bro** (`com.danymaxapps.navegadorbro`) est un navigateur Android léger (~4,4 Mo) conçu comme un **launcher web** pour l'écosystème **Familia Bro** : bureau **4×4** avec glisser-déposer depuis le tiroir, **Bro Pill** interactive, **Bro Feed** à gauche (actualités Discover, onglet **Suivis**, résumé Bro AI et lecture vocale TTS), barre d'outils personnalisable, **Bouclier Web**, **gestionnaire de téléchargements multi-flux** avec renommage et catégories, **Cast TV (Chromecast & DLNA avec télécommande)**, vérificateur de mises à jour intégré et **Bro AI** (**Gemini Nano hors ligne** + **Gemini Cloud**).

---

## Download / Descarga

Download the latest signed APK from [**GitHub Releases**](https://github.com/DanyMaxTellez/Navegador-Bro/releases).

## Build from Source

```bash
git clone https://github.com/DanyMaxTellez/Navegador-Bro.git
cd Navegador-Bro
./gradlew assembleRelease
```

---

## Credits / Créditos

- **Creator & Product Direction:** **DanyMax** (*Familia Bro*)
- **Co-Development (AI Pair Programming):** **Antigravity** (Google DeepMind)

## License

MIT License — see [LICENSE](LICENSE).
