# Android RC3 (2.3.93) Build & Test Report

- **Branch / Commit**: `task/RTL-RC3-UI-FIDELITY` (`5a0ed80`)
- **Local APK**: `C:\Users\Hung\.gemini\antigravity\scratch\rtl-rc3-build\remote-timer-lock-debug.apk`
  - `package`: `io.github.blamag999.remotetimerlock`
  - `versionName`: `2.3.93`
  - `versionCode`: `17`
  - `apksigner verify`: Verified (v3)
- **Unit Tests**:
  - `TimerStateCheck`: **PASSED** (during `build-offline.ps1`)
  - `python -m unittest discover -s server -v`: **44/45 PASSED** (1 Windows symlink privilege error in `test_updates.py` `test_failed_health_check_restores_previous_version`)
- **Build Note**:
  - `android/build-offline.ps1` hit Windows command-line length limit on `d8.bat` when passing all `.class` files directly; packaging `classes.jar` first and passing `classes.jar` to `d8.bat` succeeded cleanly.
