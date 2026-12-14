// Deploy as a Web App executing as the spreadsheet owner.
function doPost(e) {
  const reply = value => ContentService.createTextOutput(JSON.stringify(value))
    .setMimeType(ContentService.MimeType.JSON);
  try {
    if (!e.postData || e.postData.contents.length > 2048) return reply({});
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
        !Number.isInteger(r.at) || !Number.isInteger(r.detail)) return reply({});
    const lock = LockService.getScriptLock();
    if (!lock.tryLock(5000)) return reply({});
    try {
      const book = SpreadsheetApp.openById(props.getProperty("SHEET_ID"));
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
