# PixelDoc v1.0 — Build Notes

**Status: source written, NOT compiled locally.** This sandbox blocks Java
processes from using the network ("Other TCP connections is turned off"), so
Gradle cannot download dependencies here — the same limit PixelDL/PixelClip
hit. PixelDoc builds the same way: push `~/workspace/pixeldoc-gh/` to a
GitHub repo and let the GitHub Actions workflow build the APK. Nothing has
been pushed anywhere; Ali creates the repo himself, like he did for
PixelDL/PixelClip.

## What it is

One lightweight offline reader for PDF, DOCX, XLSX/CSV and PPTX.
Zero permissions (no INTERNET, no storage), zero network calls, no ads.
Release target ≤8 MB with R8 (Ali relaxed the original sub-5 MB limit
2026-12-03).

- Package `com.alinawaz.pixeldoc`, versionName 1.0 / versionCode 1
- minSdk 26, targetSdk 34, arm64-v8a only (same as PixelDL/PixelClip)
- Kotlin + Jetpack Compose, retro-technical blueprint design system
  (Light `#EAE6DF`/`#00FF00` + Dark Terminal Chrome `#1A1A1A`)

## Files

| File | Role |
| --- | --- |
| `MainActivity.kt` | Multi-tab manager, SAF picker, ACTION_VIEW intents, search bar, night/theme toggles, About privacy card, Strip & Share bar |
| `ui/theme/Color.kt` / `Type.kt` / `Theme.kt` | Both color-token sets, Press Start 2P / VT323 / JetBrains Mono, dark-chrome green rules |
| `ui/theme/RetroComponents.kt` | Bracketed buttons, doc tabs, stepped-border cards, window title bars, system alert, tick rulers |
| `data/DocumentRouter.kt` | MIME + extension routing (octet-stream fallback), display-name query, SHA-256 resume key |
| `data/ReadingStateStore.kt` | DataStore resume: page / scroll / zoom per document |
| `ui/reader/PdfViewerScreen.kt` | Native PdfRenderer, LazyColumn pages, LruCache bitmaps, pinch + double-tap zoom, night ColorMatrix, floating scrubber, PNG export, API 35+ text via reflection |
| `ui/reader/OfficeWebViewScreen.kt` | Offline-locked WebView + WebViewAssetLoader; serves assets and streams doc bytes at `/doc/file`; findAllAsync search; scroll save/restore |
| `assets/office.html` | Local renderers: docx-preview (DOCX), SheetJS mini (XLSX/CSV, sheet tabs + sticky header), custom JSZip XML parser (PPTX slide cards), night CSS |
| `assets/*.js` | jszip 3.10.1, docx-preview 0.3.5, xlsx.mini 0.18.5 — downloaded by CI, gitignored (416 KB total) |
| `.github/workflows/build.yml` | JDK 17 + Gradle 8.9, downloads fonts + JS libs, decodes keystore, `assembleRelease`, publishes release v1.0 |

## Spec fixes applied (flagged to Ali 2026-12-03, approved by "build full v1")

1. **WebViewAssetLoader instead of `file:///android_asset/`** —
   `allowFileAccess = false` blocks file:// asset loads. Same offline lock,
   correct door. Doc bytes stream through a virtual `/doc/file` handler, so
   no Base64 bloat and nothing is copied to storage.
2. **PDF text search/copy needs API 35+** — compileSdk here is 34, so text
   access is reflective and guarded; below API 35 the UI says so plainly
   instead of failing. Office search (findAllAsync) works everywhere.
3. **PPTX has no JS library** — custom JSZip + slide-XML parser renders
   each slide as a simplified text card (title + body text). Layout,
   images and shapes are NOT reproduced. Honest v1 limit.

## Known limitations (v1, by design)

- View-only everywhere. No editing, no annotations.
- DOCX layout is docx-preview's rendering — close, not Word-perfect.
- XLSX shows values + basic table; charts/images/formula results beyond
  cached values are not rendered.
- Only the active tab is composed; switching tabs reloads that document
  and restores its saved page/scroll. Keeps memory flat, no OOM from tabs.
- `.doc` / `.xls` / `.ppt` (old binary formats) are not supported.

## To ship (Ali's steps, same as PixelDL/PixelClip)

1. Create empty public repo **mr-ans-2006/pixeldoc** on GitHub.
2. Add it to the Muse GitHub App repository selection (keep the others ticked).
3. Say "push PixelDoc" — code goes up file-by-file via the connector;
   `.github/workflows/build.yml` must go through the signed-in browser
   upload (connector cannot write workflow files).
4. Actions builds the release APK and publishes release **v1.0**; verify the
   asset on the release page itself, then download + install on the phone.

## Uncertainties to verify on first CI build & device test

1. **APK size ≤8 MB** — Compose + Material3 + WebKit + DataStore + 3 JS
   libs + 3 fonts with R8. Estimate fits, CI prints the real size.
2. **docx-preview global name** — the UMD build exposes `docx.renderAsync`.
   If the CDN build differs, office.html needs the right global.
3. **SheetJS `sheet_to_html`** output shape for the sticky-header CSS
   (`tr:first-child td`). Verify on a real XLSX.
4. **API 35 PDF text reflection** — `getTextContents()`/`getText()` names
   are best-effort; guarded so failure only disables PDF text features.
5. **Signing** — `keystore.b64` is byte-identical to PixelClip's (copied
   2026-12-03), decoded in CI to `$PIXELDOC_KEYSTORE`.
