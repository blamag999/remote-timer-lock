# Android RC3 (2.3.93) Visual QA Report

- **Branch / Commit**: `task/RTL-RC3-UI-FIDELITY` (`5a0ed80`)
- **Baseline**: `docs/ui-baseline/RTL-android-preview-v6.html`
- **Target**: Android RC3 `2.3.93` (`versionCode 17`)
- **Emulator**: `rtl_qa_api34`, Android 14 (API 34), `1080×2340` @ `440dpi` (~`393×851 dp`), Soft Blue Light theme

| Screen / Area | HTML V6 Baseline | Android RC3 Capture | Status | Notes |
|---|---|---|---|---|
| Thử thách từ vựng (offline/retry) | `baseline-v6/04-learning-start.png` | `after-rc3/03-learning-offline.png` | PASS | Centered header, balanced margins, uniform buttons (`Thử lại`, `Quay lại`) |
| Cài đặt — Giao diện | `baseline-v6/08-settings-appearance.png` | `after-rc3/08-settings-appearance.png`, `08b-settings-appearance-bottom.png` | PASS | Soft Blue/Indigo/Warm Neutral chips, Light/Dark/System pills, Floating Clock controls, PIN section |
| Cài đặt — Hệ thống | `baseline-v6/09-settings-system.png` | `after-rc3/09-settings-system.png` | PASS | Connection, Token, Manual URL, LAN direct toggle, Diagnostics, Update (`2.3.93`) |
| Quiz modes (Chọn hình, Chọn từ, Điền chữ, Ghi nhớ, Nhập từ, Xếp chữ, Ghép cặp) & Kết quả | `baseline-v6/06-quiz-*`, `07-learning-results.png` | *Not reached in emulator* | PARTIAL | Local test server pairing from `ParentActivity` did not complete during automated run; requires paired TX3 server or pre-paired device to step through live 10-question quiz |
