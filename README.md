# Navegador Bro (Bro Browser)

Lightweight (**~3.7 MB**), privacy-first Android **"Browser Launcher"** built with **Kotlin + Jetpack Compose** as part of the **Familia Bro** ecosystem.

> **Languages / Idiomas / Langues:** **Español · English · Français** *(automatic system & Android 13+ per-app language support)*

---

## Screenshots / Capturas

| Home Launcher | Feed Side Menu | Alphabetical Web Drawer | Dynamic Categories |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/01_home_launcher.jpg" width="200"/> | <img src="screenshots/02_side_menu.jpg" width="200"/> | <img src="screenshots/03_web_drawer.jpg" width="200"/> | <img src="screenshots/05_ai_category.jpg" width="200"/> |

| Bro AI Assistant | Bro AI Chat | Gemini Nano (Offline) & Cloud | Stacked Tabs & Incognito |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/06_bro_ai_welcome.jpg" width="200"/> | <img src="screenshots/07_bro_ai_chat.jpg" width="200"/> | <img src="screenshots/08_bro_ai_settings.jpg" width="200"/> | <img src="screenshots/09_tabs_switcher.jpg" width="200"/> |

| Page Actions Menu | Media Sniffer (HLS) | ExoPlayer Preview | Multi-Thread Downloads |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/10_page_menu.jpg" width="200"/> | <img src="screenshots/11_media_sniffer.jpg" width="200"/> | <img src="screenshots/12_media_preview.jpg" width="200"/> | <img src="screenshots/13_downloads_multithread.jpg" width="200"/> |

---

## Key Features

- **Launcher-Style Home Screen:** Customizable wallpaper from gallery, live Weather & Clock cards, glass Dock with instant local bookmark/history suggestions, voice search, Lens, and 5 pinned shortcuts.
- **Alphabetical Web Drawer & Gestures:**
  - Swipe up on the **desktop** → A–Z Web Drawer with dynamic categories and instant search.
  - Swipe up on the **Dock** → Stacked Recent Tabs switcher (tap outside to return Home).
  - Swipe right → Feed sidebar menu.
- **Privacy & Web Shield:** Updatable ABP/hosts AdBlock filter lists, cosmetic & YouTube ad scriptlets, URL tracking cleaner, HTTPS-Only mode, Anti-Redirect shield, isolated Incognito Mode (ON/OFF toggle with automatic profile wipe), and one-tap Burn Session.
- **Power Browsing:** Reader Mode, Smart Web Dark Mode, In-Page Translator (ES/EN/FR), Find in Page, Desktop Mode, long-press link/image context menu, install websites as standalone fullscreen Web Apps, and native Android 12+ Picture-in-Picture.
- **Multi-Thread Downloader & Media Sniffer:** 1DM-style segmented downloads, HLS (`.m3u8`) support, and built-in Media3 ExoPlayer preview.
- **Bro AI (Dual Engine):**
  - **Gemini Nano (Offline / NPU)** via Android AICore (`ML Kit GenAI Prompt`) with strict resource release on exit.
  - **Gemini Cloud (SSE Streaming)** with live Google Search Grounding and clickable sources.
  - Full browser control (bookmark CRUD, auto-categorization, parallel duplicate/dead-link auditor), multi-chat history, private personal memory, voice dictation, and play/stop TTS.
- **Backup & Universal Import:** Full JSON backup/restore plus HTML & Chrome/Soul Browser bookmark import/export.
- **Minimal Permissions:** Only `INTERNET` and `ACCESS_NETWORK_STATE`.

---

## Resumen (Español)

**Navegador Bro** es un navegador Android ligero (~3.7 MB) diseñado como un **launcher web**: escritorio con clima, reloj, fondo personalizable y Dock inteligente; cajón alfabético A–Z con categorías dinámicas; **Escudo Web** (AdBlock, anti-redirecciones, solo HTTPS, modo incógnito aislado y quemar sesión); **descargador multi-hilo con detector multimedia y vista previa ExoPlayer**; y **Bro AI** con motor dual (**Gemini Nano offline** + **Gemini Nube**).

## Résumé (Français)

**Navigateur Bro** est un navigateur Android léger (~3,7 Mo) conçu comme un **launcher web** : écran d'accueil avec météo, horloge, fond personnalisable et Dock ; tiroir alphabétique A–Z ; **Bouclier Web** (bloqueur de pubs, anti-redirection, HTTPS uniquement, navigation privée isolée) ; **téléchargeur multi-flux avec détecteur média et aperçu ExoPlayer** ; et **Bro AI** (**Gemini Nano hors ligne** + **Gemini Cloud**).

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
