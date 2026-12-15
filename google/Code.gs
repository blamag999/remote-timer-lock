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
      "ota_check","ota_download","ota_install","process_exit","timer_restore","usage","sync"];
    if (!Number.isInteger(r.sent) || Math.abs(Date.now() / 1000 - r.sent) > 300 ||
        typeof r.id !== "string" || !/^[a-f0-9]{32}$/.test(r.id) ||
        typeof r.device !== "string" || !/^[a-f0-9]{24}$/.test(r.device) ||
        !codes.includes(r.code) || (!["windows", "android"].includes(r.platform) && !(r.code==="sync" && r.platform==="unknown")) ||
        typeof r.version !== "string" || !/^[a-zA-Z0-9.+_-]{1,32}$/.test(r.version) ||
        !Number.isInteger(r.at) || r.at <= 0 || r.at >= 1e13 ||
        (r.code !== "usage" && (!Number.isInteger(r.detail) || r.detail < -100 || r.detail > 65535)))
      return reply({});
    const probe = r.version === "TEST" && r.device === "0".repeat(24);
    if (r.code === "network" && !probe) return reply({ack:r.id});
    r.name = typeof r.name === "string" ? r.name.trim().slice(0,64).replace(/^[=+@-]/, "'$&") : "";
    const lock = LockService.getScriptLock();
    if (!lock.tryLock(5000)) return reply({});
    try {
      const book = SpreadsheetApp.openById(props.getProperty("SHEET_ID"));
      if (r.code === "sync") {
        if (!Number.isSafeInteger(r.seen) || r.seen < 0 || r.seen >= 1e13 ||
            !Array.isArray(r.history) || r.history.length > 5) return reply({});
        for (const h of r.history) {
          if (typeof h.id !== "string" || !/^[a-f0-9]{32}$/.test(h.id) ||
              !Number.isInteger(h.at) || h.at <= 0 || h.at >= 1e13) return reply({});
          // A current OS/app version is not necessarily the historical version.
          storeUsage_(book, {device:r.device,name:r.name,platform:r.platform,version:"unknown",
            id:h.id,at:h.at,apps:h.apps,minutes:h.minutes,seq:h.seq,source:h.source,replay:true});
        }
        if (!r.history.length) storeDevice_(book,r);
        SpreadsheetApp.flush();
        return reply({ack:r.id});
      }
      if (!probe && r.name && Number.isSafeInteger(r.seen) && r.seen>0 && r.seen<1e13)
        storeDevice_(book,{...r,at:r.seen});
      if (r.code === "usage") {
        storeUsage_(book, r);
        const total = r.apps.reduce((sum,pair)=>sum+pair[1],0);
        if (!r.minutes || total <= r.minutes*60000) return reply({ack:r.id});
        r.code = "usage_overrun";
        r.detail = 0;
      }
      const sheet = book.getSheetByName("Errors") || book.insertSheet("Errors");
      const headers = ["Nhận lúc","Thiết bị","Nền tảng","Phiên bản","Xảy ra lúc","Lỗi","Mã",
        "ID","Tên máy","Số lần","Trạng thái","ID đã nhận","Bắt đầu"];
      if (!sheet.getLastRow()) sheet.appendRow(headers);
      else if (sheet.getLastColumn() < headers.length) sheet.getRange(1,1,1,headers.length).setValues([headers]);
      const n = Math.min(100,sheet.getLastRow()-1);
      const rows = n ? sheet.getRange(2,1,n,headers.length).getValues() : [];
      const ids = row => String(row[11] || row[7]).split(",");
      if (rows.some(row => row[1] === r.device && ids(row).includes(r.id))) return reply({ack:r.id});
      const index = probe ? -1 : rows.findIndex(row => row[1] === r.device && row[5] === r.code &&
        row[12] instanceof Date && r.at >= +row[12] && r.at - row[12] < 1800000 && row[9] < 1000);
      const prev = rows[index];
      const context = [];
      if (Number.isInteger(r.os) && r.os > 0 && r.os < 1000000)
        context.push((r.platform === "android" ? "API " : "Build ") + r.os);
      if (typeof r.interactive === "boolean") context.push(r.interactive ? "Đang dùng" : "Đang nghỉ");
      if (typeof r.running === "boolean") context.push(r.running ? "Đang đếm" : "Không đếm");
      if (typeof r.service === "boolean") context.push(r.service ? "Có trợ năng" : "Mất trợ năng");
      const values = [new Date(),r.device,r.platform,r.version,new Date(r.at),r.code,r.detail,r.id,
        r.name, prev ? prev[9]+1 : 1,context.join(" · "),
        (prev ? ids(prev).concat(r.id) : [r.id]).join(","),prev ? prev[12] : new Date(r.at)];
      const target = prev ? index+2 : Math.min(101,n+2);
      const date = "yyyy-mm-dd hh:mm:ss";
      sheet.getRange(target,1,1,headers.length).setNumberFormats([[date,"@","@","@",date,"@","0","@","@","0","@","@",date]])
        .setValues([values]);
      sheet.getRange(2,1,Math.min(n+(prev?0:1),100),headers.length).sort({column:1,ascending:false});
      SpreadsheetApp.flush();
      return reply({ack: r.id});
    } finally {
      lock.releaseLock();
    }
  } catch (_) {
    return reply({});
  }
}

// One row per registry ID. Keep the last known client metadata across TX3 restarts.
function storeDevice_(book,r) {
  const sheet = book.getSheetByName("Devices") || book.insertSheet("Devices");
  if (!sheet.getLastRow()) sheet.appendRow(["Thiết bị","Tên máy","Nền tảng","Phiên bản","Liên lạc cuối","Đồng bộ"]);
  const last = sheet.getLastRow();
  const rows = last > 1 ? sheet.getRange(2,1,last-1,6).getValues() : [];
  const i = rows.findIndex(row=>row[0]===r.device);
  const old = rows[i] || [];
  if (old[5] instanceof Date && +old[5] > r.at) return;
  const target = i<0 ? last+1 : i+2;
  if (target>sheet.getMaxRows()) sheet.insertRowsAfter(sheet.getMaxRows(),100);
  const date = "yyyy-mm-dd hh:mm:ss";
  sheet.getRange(target,1,1,6).setNumberFormats([["@","@","@","@",date,date]])
    .setValues([[r.device,r.name,r.platform==="unknown" ? old[2]||"" : r.platform,
      r.version==="unknown" ? old[3]||"" : r.version,
      r.seen && (!old[4] || r.seen > +old[4]) ? new Date(r.seen) : old[4]||"",new Date(r.at)]]);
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
    if (r.replay) {
      r.platform = row[2] || r.platform;
      r.version = row[3] || r.version;
      r.minutes = r.minutes || Number(row[9]) || 0;
    }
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
