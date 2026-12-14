// Deploy as a Web App executing as the spreadsheet owner.
function doPost(e) {
  const reply = value => ContentService.createTextOutput(JSON.stringify(value))
    .setMimeType(ContentService.MimeType.JSON);
  try {
    if (!e.postData || e.postData.contents.length > 100000) return reply({});
    const props = PropertiesService.getScriptProperties();
    const secret = props.getProperty("ERROR_SECRET");
    const {payload, signature} = JSON.parse(e.postData.contents);
    if (!secret || secret.length < 32 || typeof payload !== "string") return reply({});
    const mac = Utilities.computeHmacSha256Signature(payload, secret, Utilities.Charset.UTF_8)
      .map(b => (b & 255).toString(16).padStart(2, "0")).join("");
    if (mac !== signature) return reply({});
    const r = JSON.parse(payload);
    if (!Number.isInteger(r.sent) || Math.abs(Date.now() / 1000 - r.sent) > 300 ||
        !/^[a-f0-9]{32}$/.test(r.id) || !/^[a-f0-9]{24}$/.test(r.device) ||
        !/^[a-z_]{1,40}$/.test(r.code) || !["windows", "android"].includes(r.platform) ||
        !/^[a-zA-Z0-9.+_-]{1,32}$/.test(r.version) ||
        !Number.isInteger(r.at) || (r.code !== "usage" && !Number.isInteger(r.detail))) return reply({});
    const lock = LockService.getScriptLock();
    if (!lock.tryLock(5000)) return reply({});
    try {
      const book = SpreadsheetApp.openById(props.getProperty("SHEET_ID"));
      if (r.code === "usage") {
        storeUsage_(book, r);
        return reply({ack: r.id});
      }
      const sheet = book.getSheetByName("Errors") || book.insertSheet("Errors");
      if (!sheet.getLastRow()) sheet.appendRow(["Nhận lúc", "Thiết bị", "Nền tảng", "Phiên bản",
        "Xảy ra lúc", "Lỗi", "Mã", "ID"]);
      const n = sheet.getLastRow() - 1;
      const rows = n ? sheet.getRange(2, 1, n, 8).getValues() : [];
      if (!rows.some(row => row[7] === r.id && row[1] === r.device)) {
        const values = [new Date(), r.device, r.platform, r.version, new Date(r.at), r.code, r.detail, r.id];
        const target = n < 100 ? n + 2 : 101;
        sheet.getRange(target, 1, 1, 8).setNumberFormats([["yyyy-mm-dd hh:mm:ss","@","@","@",
          "yyyy-mm-dd hh:mm:ss","@","0","@"]]).setValues([values]);
        sheet.getRange(2, 1, Math.min(n + 1, 100), 8).sort({column: 1, ascending: false});
        SpreadsheetApp.flush();
      }
      return reply({ack: r.id});
    } finally {
      lock.releaseLock();
    }
  } catch (_) {
    return reply({});
  }
}

// One cumulative snapshot per device and unlock run. Never add retries to totals.
function storeUsage_(book, r) {
  if (typeof r.seq !== "string" || !/^[0-9]{1,19}$/.test(r.source) ||
      !Number.isInteger(r.minutes) || r.minutes < 0 || r.minutes > 1440 ||
      !/^[1-9][0-9]{0,18}$/.test(r.seq) || !Array.isArray(r.apps) ||
      !r.apps.length || r.apps.length > 100 || !r.apps.every(pair =>
        Array.isArray(pair) && pair.length === 2 && typeof pair[0] === "string" &&
        pair[0].length > 0 && pair[0].length <= 120 && Number.isSafeInteger(pair[1]) && pair[1] > 0))
    throw Error("Invalid usage");
  const sheet = book.getSheetByName("Usage") || book.insertSheet("Usage");
  if (!sheet.getLastRow()) sheet.appendRow(["Cập nhật", "Thiết bị", "Nền tảng", "Phiên bản",
    "Lượt", "Thứ tự", "Tổng (ms)", "Ứng dụng (ms)", "Lệnh", "Phút cấp"]);
  const n = Math.min(100, sheet.getLastRow() - 1);
  const rows = n ? sheet.getRange(2, 1, n, 6).getValues() : [];
  const index = rows.findIndex(row => row[1] === r.device && row[4] === r.id);
  if (index >= 0) {
    const prev = String(rows[index][5]);
    if (prev.length > r.seq.length || (prev.length === r.seq.length && prev >= r.seq)) return;
  } else if (n === 100 && rows[99][0].getTime() > r.at) return;
  const target = index >= 0 ? index + 2 : Math.min(101, n + 2);
  const total = r.apps.reduce((sum, pair) => sum + pair[1], 0);
  sheet.getRange(target, 1, 1, 10).setNumberFormats([["yyyy-mm-dd hh:mm:ss","@","@","@","@","@","0","@","@","0"]])
    .setValues([[new Date(r.at), r.device, r.platform, r.version, r.id, r.seq, total, JSON.stringify(r.apps), r.source, r.minutes]]);
  sheet.getRange(2, 1, Math.min(100, n + (index < 0 ? 1 : 0)), 10).sort({column: 1, ascending: false});
  SpreadsheetApp.flush();
}
