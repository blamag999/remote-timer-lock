# RTL Web UI Standard v1.0 — approved Preview V5 (2026-12-17)

Status: visual design accepted by owner; production implementation and runtime acceptance pending. This standard supersedes conflicting Web layout guidance in older design documents, not timer, security, learning or data rules.

## Layout and interaction
- Five independent tabs: Tổng quan, Thiết bị, Học tập, Lịch sử, Cài đặt. Flat, compact layout; no decorative cards, redundant headings or stretched grid rows. One function has one management location.
- Tổng quan: compact device selector and refresh; device name conveys connection status; fixed slots for timer state, prominent tabular countdown, adjacent bordered lock button, version/poll/last contact. Grant stepper minus/plus 15, editable integer 1–60, default 30, no native spinner. Preserve existing command semantics.
- Thiết bị: add name and optional token (secure generation when blank); table columns device, token, pairing, profile. Rename icon adjacent to name; copy and unpair icons adjacent to token, aligned in fixed slots. Unpair retains token and requires confirmation. Profile selection auto-saves with feedback; allow offline/running/unreported devices, reject known Windows; no timer changes. Token access remains authenticated; do not log secrets.
- Học tập: create profile, profile table with rename icon next to name, independent profile selector adjacent to progress heading; read-only assigned device list, bank selection, progress, reward balance. Import file and button; export scope (all/mastered/due), format JSON/CSV/TSV and button. No device assignment/control here. Legacy migration belongs here with explicit source and target and existing safeguards.
- Lịch sử: compact tables, preserve filters and usage history.
- Cài đặt: compact theme select, adjacent segmented light/dark/system control, immediate application, no preview button; update section then Google Sheets.
- Use shared tokens for spacing, typography, borders, controls and six theme palettes. Soft Blue default, Indigo neutral gray-purple dark, Warm Neutral charcoal warm dark. Preserve approved V5 appearance.
- Connection colors on device names: green online, red offline, gray never seen/unknown. No separate connection column/label; accessible text and tooltip required, not color alone.
- Fixed control slots and table columns; ellipsis for long names/tokens with accessible full value; stable timer width and reserved feedback space. No layout shift on data refresh, selection, errors, dialogs or status change. Responsive overflow confined to tables; no page-wide horizontal scroll. Touch targets at least 44 CSS px.
- All confirmations and edits use one shared themed dialog pattern with focus management, Escape/cancel, accessible labels and focus restoration. No native alert/confirm/prompt. Icon buttons have accessible names and visible focus. Destructive actions explicitly confirmed.
- Use approved ui-copy.md terminology; short labels, no redundant text. New wording requires approval.

## Change gate
Before changing Web UI, read this standard and approved preview. Reuse components, do not redesign accepted sections. Generate interactive offline mock preview from proposed layout; owner approves visual changes before packaging. Keep mock data separate from production. Test desktop/mobile widths 320/768/1200, six theme combinations, long names/tokens, all device states, keyboard and touch, dialog focus, assignment success/failure, no layout shift, no console errors, and existing server/API regressions. Verify WCAG AA contrast. Record evidence and remaining limitations. No Actions, release, OTA or merge without owner authorization. Preview approval is not production acceptance.

## PIN Android đã duyệt

Trên Tổng quan, giữ bộ chọn phút đã duyệt. Thiết bị Android hỗ trợ PIN dùng **Tạo PIN cấp giờ**, **Tạo PIN Ra ngoài** và **Thu hồi PIN**. Hiện mã qua hộp thoại và xác nhận trước khi thu hồi. Nút Khóa cũng kết thúc Ra ngoài. Thiết bị cũ giữ nút Cho phép sử dụng.
