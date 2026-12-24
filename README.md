# Sudoku & Arrows GO! (No Ads, 100% Offline)

Aplicație Android nativă (`Kotlin + Jetpack Compose + Material 3`), creată pentru a juca **Sudoku** (9×9, Fast, 16×16, Daily Challenge) și **Arrows GO!** fără reclame, fără evenimente și fără turnee.

## Instalare rapidă pe telefon
Descarcă APK-ul din secțiunea **Releases** a acestui repository (`SudokuNoAds-v1.6.0.apk`) și deschide-l pe telefon (Android 8.0+).

## Caracteristici
- **Zero reclame, zero tracking, fără permisiune `INTERNET`** (doar `VIBRATE` pentru feedback haptic).
- **Classic Sudoku 9×9**: 6 dificultăți (`Beginner`, `Easy`, `Medium`, `Hard`, `Expert`, `Extreme`), `Lv#`, progres `★/60`, soluție unică verificată și **Auto Complete** (buton glisant lateral în finalul jocului, când mai rămân ultimele celule).
- **Mod `Fast`** (blitz rapid 9×9) și **mod `16×16`** (`1–9` și `A–G`, tastatură pe 2 pagini).
- **Daily Challenge** cu calendar lunar și streak zilnic.
- **Arrows GO! (2D până la 100×100, 20 forme, Laborator & Spațiu 3D până la 36×36×36, cu Pauză & Reluare)**: 16 niveluri 2D signature + generator algoritmic infinit (20 forme geometrice/artistice: `Star`, `Butterfly`, `Crescent`, `Galaxy`, `Skull`, `Crown`, `Infinity`, `Lightning`, `Pine Tree`, `Labyrinth`, `Heart`, `Islands` ș.a., 5 algoritmi), **Laborator de Matrice** (`4×4`..`100×100`), **Spațiu 3D interactiv** (`3×3×2`..`36×36×36`, săgeți subțiri cu vârfuri conice curbate, 16 sculpturi 3D, 4 algoritmi 3D, slicer Z) și **Pauză & Reluare de unde ai rămas** (auto-salvare la fiecare mutare, ieșire sau trecere în fundal, atât pentru 2D cât și 3D și Laborator).
- **Smart Hint & Fast Pencil**: nelimitate și gratuite; indicii logice pas cu pas.
- **17 strategii Sudoku** cu lecții vizuale interactive pe tablă 9×9.
- **Statistici locale, Favorite, teme de tablă** (`Classic`, `Warm Paper`, `Mint`, `Midnight`), `Light/Dark/System`, **English & Română**.
- **Sunete sintetizate offline** și vibrații.

## Build local
Necesită JDK 21 și Android SDK (API 36). Din folderul proiectului:
```powershell
gradle testDebugUnitTest assembleDebug
```
APK-ul generat va fi în `app/build/outputs/apk/debug/app-debug.apk`.
