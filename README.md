# Navegador Bro (Bro Browser)

[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)](https://github.com/DanyMaxTellez/Navegador-Bro/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Package](https://img.shields.io/badge/Package-com.danymaxapps.navegadorbro-0EA5E9)](https://github.com/DanyMaxTellez/Navegador-Bro/releases)
[![APK Size](https://img.shields.io/badge/APK-~4.3%20MB-10B981)](https://github.com/DanyMaxTellez/Navegador-Bro/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-F59E0B)](LICENSE)

Lightweight (**~4.3 MB**), privacy-first Android **"Browser Launcher"** built with **Kotlin + Jetpack Compose** as part of the **Familia Bro** ecosystem (seamlessly integrated with **Launcher Bro**).

> **Languages / Idiomas / Langues:** **Español · English · Français** *(automatic system & Android 13+ per-app language support)*

> [!IMPORTANT]
> **Cambio de nombre de paquete desde v2.5.0 / Package Name Change (`com.danymaxapps.navegadorbro`):**
> Para integrarse de forma nativa y unificada con el ecosistema **Familia Bro** (junto a **Launcher Bro**), el identificador oficial de la app cambió de `com.DanyMax.navegador.bro` a **`com.danymaxapps.navegadorbro`**.
> Si vienes de `v2.3.1` o anterior, exporta tus marcadores desde **Copia de seguridad** antes de desinstalar la versión antigua e impórtalos en `v2.5.0`. A partir de aquí, todas las versiones futuras actualizarán encima sin desinstalar.

---

## Screenshots / Capturas

| Home Launcher | Bro Feed · Discover & Bro AI | Bro Feed · Seguidos | Alphabetical Web Drawer |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/01_home_launcher.jpg" width="200"/> | <img src="screenshots/14_bro_feed_discover.jpg" width="200"/> | <img src="screenshots/15_bro_feed_following.jpg" width="200"/> | <img src="screenshots/03_web_drawer.jpg" width="200"/> |

| Feed Side Menu | Dynamic Categories | Bro AI Assistant | Bro AI Chat |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/02_side_menu.jpg" width="200"/> | <img src="screenshots/05_ai_category.jpg" width="200"/> | <img src="screenshots/06_bro_ai_welcome.jpg" width="200"/> | <img src="screenshots/07_bro_ai_chat.jpg" width="200"/> |

| Gemini Nano (Offline) & Cloud | Stacked Tabs & Incognito | Page Actions Menu | Media Sniffer (HLS) |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/08_bro_ai_settings.jpg" width="200"/> | <img src="screenshots/09_tabs_switcher.jpg" width="200"/> | <img src="screenshots/10_page_menu.jpg" width="200"/> | <img src="screenshots/11_media_sniffer.jpg" width="200"/> |

| ExoPlayer Preview & TV Cast | Multi-Thread Downloads |
| :---: | :---: |
| <img src="screenshots/12_media_preview.jpg" width="200"/> | <img src="screenshots/13_downloads_multithread.jpg" width="200"/> |

---

## Key Features

- **Bro Feed (Discover · Familia Bro):**
  - Vibrant **Launcher Bro–inspired cards** with pull-to-refresh, scrollable header, and floating back-to-top (`↑`) button.
  - **«Seguidos»** keyword-based tab (follow any keyword like *Google Antigravity* regardless of publisher) + **«No me interesa»** topic muting, both synced with **Bro AI** memory.
  - **«Resumen del día · Bro AI»** compact expandable card with one-tap copy, regenerate, and **«Preguntar a Bro AI»** chat continuation.
  - **Smart Voice Reading (TTS):** reads full cleaned news articles (cached offline in `tts_cache`, stripping links and clutter).
  - **Configurable Home Integration:** enable/disable Bro Feed and choose **Left or Right side** from the side menu, plus a standalone **`Bro Feed`** activity and `ContentProvider` (`content://com.danymaxapps.navegadorbro.feed/articles`) built for **Launcher Bro**.
- **Launcher-Style Home Screen & Gestures:**
  - Customizable wallpaper, live Weather & Clock cards, glass Dock with local bookmark/history suggestions, voice search, native Play Services **QR Scanner** (zero camera permissions), and 5 pinned shortcuts.
  - Swipe up on **desktop** → A–Z Web Drawer with cached favicons and dynamic categories.
  - Swipe up on **Dock / toolbar** → Stacked Recent Tabs switcher (Incognito left · counter center · `+` right · Android-style «Cerrar todo» pill).
  - Swipe horizontally on **Home** → Bro Feed (configurable side).
  - Pull down at top of any web page → Reload (with smart inner-scroll guard).
- **Privacy & Web Shield:**
  - Updatable ABP/hosts AdBlock filter lists, cosmetic & YouTube ad scriptlets, URL tracking cleaner, HTTPS-Only mode, Anti-Redirect shield, and a **Standard Browser Mode** master toggle.
  - Isolated **Incognito Mode** and one-tap **Burn Session** with a persistent **«Conservar cuentas iniciadas»** toggle (ON by default).
- **Power Browsing & Reader Mode:**
  - Clean dark **Reader Mode** with `A-`/`A+`, crisp vector SVG controls, and built-in **optimized TTS voice reading**.
  - Smart Web Dark Mode, In-Page Translator (ES/EN/FR), Find in Page, Desktop Mode, **Open with Gemini** shortcut, standalone fullscreen Web Apps, and Android 12+ Picture-in-Picture.
- **TV Cast (Chromecast & DLNA) + Media Sniffer + Multi-Thread Downloader:**
  - **Cast to TV** with built-in **Google Cast** (Chromecast / Google TV) and **UPnP/DLNA** (Sony Bravia / Smart TVs) + local HTTP media proxy (HLS/MP4, CORS/Private Network Access, DLNA Streaming headers) and a full-screen TV remote control UI.
  - **Media Sniffer** with MP4 & HLS (`.m3u8`) video thumbnails and built-in Media3 ExoPlayer preview.
  - **Multi-Thread Downloader** with 1DM-style per-thread progress bars, auto-retry with backoff, and **batch selection & deletion** (choose history-only or also delete files from storage).
- **Bro AI (Native Browser Tab · Dual Engine):**
  - **Gemini Nano (Offline / NPU)** via Android AICore (`ML Kit GenAI Prompt`) + **Gemini Cloud (SSE Streaming)** with Google Search Grounding, clickable links, deterministic multi-tab opening, private memory, and encrypted API key storage.
- **Backup & Universal Import:** Full JSON backup/restore plus HTML & Chrome/Soul Browser bookmark import/export.

---

## Resumen (Español)

**Navegador Bro** (`com.danymaxapps.navegadorbro`) es un navegador Android ligero (~4.3 MB) diseñado como un **launcher web** dentro del ecosistema **Familia Bro**: incluye **Bro Feed** (noticias Discover estilo Launcher Bro con pestaña **Seguidos** por palabra clave, resumen diario expandible con Bro AI y lectura completa por voz TTS), escritorio con clima/reloj/fondo personalizable, cajón alfabético A–Z, **Escudo Web** (AdBlock, modo estándar, incógnito aislado y quemar sesión conservando cuentas), **envío a TV (Chromecast y DLNA/Sony Bravia con control remoto)**, **descargador multi-hilo con eliminación por lotes**, **Modo Lectura con voz TTS**, y **Bro AI** como pestaña nativa (**Gemini Nano offline** + **Gemini Nube**).

## Résumé (Français)

**Navigateur Bro** (`com.danymaxapps.navegadorbro`) est un navigateur Android léger (~4,3 Mo) conçu comme un **launcher web** pour l'écosystème **Familia Bro** : **Bro Feed** (actualités Discover avec onglet **Suivis** par mot-clé, résumé quotidien Bro AI et lecture vocale TTS), **Bouclier Web**, **Cast TV (Chromecast & DLNA avec télécommande)**, **téléchargeur multi-flux avec suppression par lots**, **Mode lecture avec TTS**, et **Bro AI** en onglet natif (**Gemini Nano hors ligne** + **Gemini Cloud**).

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
