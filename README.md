# Sudoku & Arrows GO! (No Ads, 100% Offline)

Aplicație Android nativă (`Kotlin + Jetpack Compose + Material 3`), creată pentru a juca **Sudoku** (9×9, Fast, 16×16, Daily Challenge) și **Arrows GO!** fără reclame, fără evenimente și fără turnee.

## Instalare rapidă pe telefon
Descarcă APK-ul din secțiunea **Releases** a acestui repository (`SudokuNoAds-v1.0.0.apk`) și deschide-l pe telefon (Android 8.0+).

## Caracteristici
- **Zero reclame, zero tracking, fără permisiune `INTERNET`** (doar `VIBRATE` pentru feedback haptic).
- **Classic Sudoku 9×9**: 6 dificultăți (`Beginner`, `Easy`, `Medium`, `Hard`, `Expert`, `Extreme`), `Lv#`, progres `★/60` și soluție unică verificată.
- **Mod `Fast`** (blitz rapid 9×9) și **mod `16×16`** (`1–9` și `A–G`, tastatură pe 2 pagini).
- **Daily Challenge** cu calendar lunar și streak zilnic.
- **Arrows GO!**: mod permanent de labirint cu săgeți (4 niveluri manuale + generator procedural infinit garantat rezolvabil, hint, vieți, reset, zoom/pan).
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
