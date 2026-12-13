# Dishonored — Android-Kompatibilitätsport (`arm64-v8a`)

**[English (README.md)](README.md)**

Ein Clean-Room-Android-Port (`arm64-v8a`) für **Dishonored (PC, 2012, Unreal Engine 3, Direct3D 9)** mit eigenem Rust-Cranelift-x86-32-zu-ARM64-JIT/AOT-Backend, Win32-zu-POSIX-Laufzeitumgebung, DXVK Native 1.9.2b (D3D9 -> Vulkan), CPU-PhysX 2.8 und Low-Latency-AAudio.

> **Eigene PC-Kopie erforderlich**: Dieses Repository und die fertigen APKs enthalten **keinerlei urheberrechtlich geschützte Spieldateien, Assets oder Spielcode**. Du benötigst deine eigene PC-Installation von *Dishonored* (DX9).

## Screenshots (aufgenommen auf AYN Odin 3 — Snapdragon 8 Elite)

| Launcher | Hauptmenü (60 FPS) | 3D-Gameplay — Dunwall Tower (60 FPS) |
|---|---|---|
| ![Launcher](docs/images/launcher.jpg) | ![Hauptmenü](docs/images/main-menu.jpg) | ![Dunwall Tower 3D-Gameplay](docs/images/gameplay-dunwall.jpg) |

## Funktionen
- **Dual-Mode-Architektur**:
  - **Clean-Room Lazy-JIT-APK** (direkt über GitHub Releases installierbar): Kompiliert Win32-x86-32-Code direkt auf dem Gerät zu ARM64 und speichert ihn dauerhaft im Disk-Cache (`dshjit-v1-*.bin`) für schnelle Folgestarts.
  - **Self-Build AOT-APK** (`./build.sh "/pfad/zu/Dishonored"`): Cross-kompiliert alle 6 PC-PE32-Module (`Dishonored.exe`, `binkw32.dll`, `PhysX*.dll`, `NxCharacter.dll` — ca. 95.000 Funktionen in ~8 s) lokal vorab zu ARM64 mit automatischem Lazy-JIT-Fallback.
- **Flüssige 60 FPS in 3D**: Direct3D 9 -> DXVK Native -> Vulkan mit mobilen GPU-Fixes (`USCALED`/`SSCALED`-Vertex-Emulation, UE3-2D-LUT-Fix, wählbare Auflösung `540p / 720p / 900p / Nativ`, `60 / 30 FPS`-Limit).
- **Flexible Vulkan-Treiber**: Auto (integrierter Mesa Turnip auf Adreno 6xx, System-Vulkan auf Adreno 7xx/8xx & Mali), manuelle Auswahl und **Import eigener Vulkan-Treiber** (Adrenotools-`.zip` oder `arm64-v8a`-`.so` über den Android-Dateiwähler).
- **Controller & Touch-Steuerung**: Volle XInput-Controller-Unterstützung (native Xbox-360-Tastensymbole, Trigger, Vibration) plus optionales Bildschirm-`TouchPad` mit Menü-Tippen (blendet sich bei angeschlossenem Controller automatisch aus).
- **Zweisprachiger Launcher (DE / EN)** & automatische Erkennung der in deiner PC-Kopie installierten Spielsprache.
- **Zugängliche Spielstände & Diagnose**: Spielstände unter `Android/media/ch.plum.dishonoredrecomp/saves/` (inkl. `.nomedia`); integrierte Buttons für **JIT-Cache leeren**, **Protokoll kopieren (100 Zeilen)** und **Log für GitHub exportieren** via SAF.

## Schnellstart (Lazy-JIT-APK)
1. Lade `Dishonored-Android-0.1.0-lazy.apk` von [GitHub Releases](../../releases) herunter und installiere sie auf deinem `arm64-v8a`-Gerät (Android 10+).
2. Kopiere deinen PC-Installationsordner von *Dishonored* (mit `Binaries/Win32/Dishonored.exe`, `DishonoredGame/` und `Engine/`) — oder ein ZIP-Archiv davon — auf das Gerät oder eine SD-Karte (~13 GB).
3. Starte **Dishonored**, tippe auf **Spieldaten importieren** und wähle den Ordner oder die ZIP-Datei.
4. Tippe auf **Spielen**. (Beim ersten Start wird der JIT-Cache aufgebaut; ab dem zweiten Start werden über 30.000 Funktionen direkt aus dem Cache geladen.)

## Selbst bauen (Docker)

### 1. Clean-Room Lazy-JIT-APK (ohne PC-Spieldateien)
```sh
./build.sh --lazy
# Ergebnis: out/Dishonored-Android-0.1.0-lazy.apk + out/SHA256SUMS.txt
```

### 2. Self-Build AOT-APK (maximale CPU-Leistung, lokal aus der eigenen PC-Kopie)
```sh
./build.sh "/pfad/zu/Dishonored"
# oder aus einem ZIP-Archiv:
./build.sh "/pfad/zu/Dishonored.zip"
# Ergebnis: out/Dishonored-Android-0.1.0-aot.apk + out/SHA256SUMS.txt
```

## Getestete Hardware
- **AYN Odin 3 (Snapdragon 8 Elite / Adreno 830, Android 15)**:
  - **60,0 fps** im Hauptmenü (`4,3–5,8 ms` bei 1080p) und im echten 3D-Gameplay in Dunwall Tower (`10,2–10,6 ms` bei 720p, Lazy JIT).
  - **48 kHz Low-Latency-AAudio** (Wwise + Bink DirectSound).
  - **32.154 Funktionen** beim Warmstart aus dem JIT-Cache geladen; Pausenmenü, Spielstände und Home/Resume-Lebenszyklus verifiziert.

## Rechtliches
- Siehe [LICENSE](LICENSE) und [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
- *Dishonored* ist eine Marke von ZeniMax Media Inc. / Arkane Studios. Dieses unabhängige Kompatibilitätsprojekt steht in keiner Verbindung zu Bethesda Softworks, ZeniMax Media oder Arkane Studios.
