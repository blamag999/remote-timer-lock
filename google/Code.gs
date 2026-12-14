// Deploy as a Web App executing as the spreadsheet owner.
function doPost(e) {
  const reply = value => ContentService.createTextOutput(JSON.stringify(value))
    .setMimeType(ContentService.MimeType.JSON);
  try {
    if (!e.postData || e.postData.contents.length > 100000) return reply({});
    const props = PropertiesService.getScriptProperties();
    const secret = props.getProperty("ERROR_SECRET");
    const {payload, signature} = JSON.parse(e.postData.contents);
    if (!props.getProperty("SHEET_ID") || typeof payload !== "string") return reply({});
    // Existing signed installations continue to require their configured key.
    if (secret) {
      if (secret.length < 32) return reply({});
      const mac = Utilities.computeHmacSha256Signature(payload, secret, Utilities.Charset.UTF_8)
        .map(b => (b & 255).toString(16).padStart(2, "0")).join("");
      if (mac !== signature) return reply({});
    } else if (signature !== undefined) return reply({});
    const r = JSON.parse(payload);
    const codes = ["network","pairing","accessibility_disconnect","overlay_attach","overlay_resize",
      "ota_check","ota_download","ota_install","process_exit","timer_restore","usage"];
    if (!Number.isInteger(r.sent) || Math.abs(Date.now() / 1000 - r.sent) > 300 ||
        typeof r.id !== "string" || !/^[a-f0-9]{32}$/.test(r.id) ||
        typeof r.device !== "string" || !/^[a-f0-9]{24}$/.test(r.device) ||
        !codes.includes(r.code) || !["windows", "android"].includes(r.platform) ||
        typeof r.version !== "string" || !/^[a-zA-Z0-9.+_-]{1,32}$/.test(r.version) ||
        !Number.isInteger(r.at) || r.at <= 0 || r.at >= 1e13 ||
        (r.code !== "usage" && (!Number.isInteger(r.detail) || r.detail < -100 || r.detail > 65535)))
      return reply({});
    r.name = typeof r.name === "string" ? r.name.trim().slice(0,64).replace(/^[=+@-]/, "'$&") : "";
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
        "Xảy ra lúc", "Lỗi", "Mã", "ID", "Tên máy"]);
      if (sheet.getLastColumn() < 9) sheet.getRange(1, 9).setValue("Tên máy");
      const n = sheet.getLastRow() - 1;
      const rows = n ? sheet.getRange(2, 1, n, 9).getValues() : [];
      if (!rows.some(row => row[7] === r.id && row[1] === r.device)) {
        const values = [new Date(), r.device, r.platform, r.version, new Date(r.at), r.code, r.detail, r.id, r.name];
        const target = n < 100 ? n + 2 : 101;
        sheet.getRange(target, 1, 1, 9).setNumberFormats([["yyyy-mm-dd hh:mm:ss","@","@","@",
          "yyyy-mm-dd hh:mm:ss","@","0","@","@"]]).setValues([values]);
        sheet.getRange(2, 1, Math.min(n + 1, 100), 9).sort({column: 1, ascending: false});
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
  if (typeof r.seq !== "string" || typeof r.source !== "string" || !/^[0-9]{1,19}$/.test(r.source) ||
      !Number.isInteger(r.minutes) || r.minutes < 0 || r.minutes > 1440 ||
      !/^[1-9][0-9]{0,18}$/.test(r.seq) || !Array.isArray(r.apps) ||
      !r.apps.length || r.apps.length > 100 || !r.apps.every(pair =>
        Array.isArray(pair) && pair.length === 2 && typeof pair[0] === "string" &&
        pair[0].length > 0 && pair[0].length <= 120 && Number.isSafeInteger(pair[1]) && pair[1] > 0))
    throw Error("Invalid usage");
  const sheet = book.getSheetByName("Usage") || book.insertSheet("Usage");
  if (!sheet.getLastRow()) sheet.appendRow(["Cập nhật", "Thiết bị", "Nền tảng", "Phiên bản",
    "Lượt", "Thứ tự", "Tổng (ms)", "Ứng dụng (ms)", "Lệnh", "Phút cấp", "Theo ngày (UTC+7)", "Tên máy"]);
  if (sheet.getLastColumn() < 11) sheet.getRange(1, 11).setValue("Theo ngày (UTC+7)");
  const last = sheet.getLastRow();
  // Locate the run without transferring or sorting years of data on every update.
  if (sheet.getLastColumn() < 12) sheet.getRange(1, 12).setValue("Tên máy");
  const hits = last > 1 ? sheet.getRange(2, 5, last - 1, 1)
    .createTextFinder(r.id).matchEntireCell(true).findAll() : [];
  let target = last + 1, previous = new Map(), days = {};
  for (const cell of hits) {
    const row = sheet.getRange(cell.getRow(), 1, 1, 11).getValues()[0];
    if (row[1] !== r.device) continue;
    const prev = String(row[5]);
    if (prev.length > r.seq.length || (prev.length === r.seq.length && prev >= r.seq)) return;
    target = cell.getRow();
    previous = new Map(JSON.parse(row[7]));
    days = row[10] ? JSON.parse(row[10]) : {[usageDay_(row[0].getTime())]: [...previous]};
    break;
  }
  const day = usageDay_(r.at);
  const totals = new Map(days[day] || []);
  for (const [name, ms] of r.apps) {
    const delta = ms - (previous.get(name) || 0);
    if (delta < 0) throw Error("Decreasing usage");
    if (delta) totals.set(name, (totals.get(name) || 0) + delta);
    previous.delete(name);
  }
  if (previous.size) throw Error("Incomplete usage");
  if (totals.size) days[day] = [...totals];
  const total = r.apps.reduce((sum, pair) => sum + pair[1], 0);
  if (target > sheet.getMaxRows()) sheet.insertRowsAfter(sheet.getMaxRows(), 500);
  sheet.getRange(target, 1, 1, 12).setNumberFormats([["yyyy-mm-dd hh:mm:ss","@","@","@","@","@","0","@","@","0","@","@"]])
    .setValues([[new Date(r.at), r.device, r.platform, r.version, r.id, r.seq, total,
      JSON.stringify(r.apps), r.source, r.minutes, JSON.stringify(days), r.name]]);
  SpreadsheetApp.flush();
}

function usageDay_(ms) {
  return new Date(ms + 7 * 3600000).toISOString().slice(0,10);
}
