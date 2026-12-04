# PixelDoc

A lightweight, offline-first document reader for Android. Opens **PDF, DOCX,
XLSX/CSV and PPTX** in one small app — no ads, no accounts, no tracking.

**0 PERMISSIONS | 0 NETWORK CALLS | 100% OFFLINE**

## Features

- **PDF** — native Android `PdfRenderer`, virtualized page list, pinch +
  double-tap zoom, bitmap cache, floating page scrubber `[ 84 / 200 ]`
- **DOCX / XLSX / CSV / PPTX** — rendered locally in a sandboxed WebView by
  bundled JS libraries (JSZip, docx-preview, SheetJS mini). No CDN, no
  network. Spreadsheet sheet tabs + frozen header row; PPTX slides shown as
  simplified text cards
- **Multi-tab** — browser-style tab strip; only the active document is kept
  in memory, inactive tabs keep just their saved page/scroll position
- **Smart night filter** — invert / sepia applied to the document only,
  independent of the app theme (Light Blueprint + Dark Terminal Chrome)
- **Per-document resume** — page, scroll and zoom restored automatically
- **Search** — in-document text search (Office always; PDF text on Android 15+)
- **Strip & Share** — copy clean de-hyphenated text, or export the current
  PDF page as a PNG through the Sharesheet
- **Zero-permission privacy badge** — verified in the About card

Files open through the system picker (Storage Access Framework) or by
tapping a document in Files / WhatsApp / Telegram. Files shared with a
generic `application/octet-stream` type still open — PixelDoc routes by
filename extension as a fallback.

## Development

- Kotlin + Jetpack Compose, minSdk 26, targetSdk 34, arm64-v8a
- No Apache POI, no third-party PDF SDK, no Retrofit/Firebase — the release
  APK stays under 8 MB with R8 minification
- Fonts and the JS renderers are downloaded by CI at build time and bundled
  into the APK; the repo itself stays text-only
- Built by GitHub Actions (`.github/workflows/build.yml`) and signed with a
  fixed keystore (`keystore.b64`, same key as PixelDL/PixelClip) so updates
  install over older builds

## License

MIT
