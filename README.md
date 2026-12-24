# Sudoku & Arrows GO! (No Ads, 100% Offline)

Aplicație Android nativă (`Kotlin + Jetpack Compose + Material 3`), creată pentru a juca **Sudoku** (9×9, Fast, 16×16, Daily Challenge) și **Arrows GO!** fără reclame, fără evenimente și fără turnee.

## Instalare rapidă pe telefon
Descarcă APK-ul din secțiunea **Releases** a acestui repository (`SudokuNoAds-v1.3.0.apk`) și deschide-l pe telefon (Android 8.0+).

## Caracteristici
- **Zero reclame, zero tracking, fără permisiune `INTERNET`** (doar `VIBRATE` pentru feedback haptic).
- **Classic Sudoku 9×9**: 6 dificultăți (`Beginner`, `Easy`, `Medium`, `Hard`, `Expert`, `Extreme`), `Lv#`, progres `★/60` și soluție unică verificată.
- **Mod `Fast`** (blitz rapid 9×9) și **mod `16×16`** (`1–9` și `A–G`, tastatură pe 2 pagini).
- **Daily Challenge** cu calendar lunar și streak zilnic.
- **Arrows GO! (2D, Forme, Laborator & Spațiu 3D)**: 12 niveluri signature + generator algoritmic infinit cu 10 forme (`Matrix`, `Diamond`, `Cross`, `Heart`, `Ring`, `Hourglass`, `Islands`, `Arrow`, `Fortress`, `Octagon`), 5 algoritmi de generare (`Reverse Peel`, `Bottleneck`, `Serpent Coil`, `Ray Weave`, `Symmetric`), **Laborator de Matrice** (`4×4` până la `14×14`) și **Spațiu 3D interactiv** (`3×3×2` până la `6×6×6`, rotire orbitală 3D, 7 sculpturi 3D, 4 algoritmi 3D, slicer pe straturi Z, toate 100% garantat rezolvabile).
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
