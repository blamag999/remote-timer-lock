"use strict";
const get = id => document.getElementById(id);
const custom = get("minutes");
const send = get("send");
const lock = get("lock");
const picker = get("device-picker");
const filter = get("history-filter");
const format = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit"
});
const states = {
  pending: "Chờ kết nối", waiting: "Sẵn sàng",
  running: "Đang sử dụng", ended: "Hết giờ", locked: "Đã khóa",
  closed: "Đã kết thúc", replaced: "Đã thay thế",
  cancelled: "Hủy do khóa", expired: "Hết hạn",
  unpaired: "Hủy do ngắt ghép"
};
let busy = false;
let connected = false;
let refreshInProgress = false;
let revision = 0;
let history = [];
let historyLimit = 10;
let devices = [];
let deviceId = "";
let usageSnapshot = null;

function minutesSelected() {
  return custom.valueAsNumber;
}

function pinDevice() {
  return devices.find(device => device.id === deviceId)?.pin_mode === true;
}

function updateControls() {
  const value = minutesSelected();
  custom.classList.add("selected");
  send.disabled = busy || !connected || !deviceId || !Number.isInteger(value) || value < 1 || value > 60;
  const usesPin = pinDevice();
  send.textContent = usesPin ? "Tạo PIN cấp giờ" : "Cho phép sử dụng";
  for (const id of ["issue-away-pin", "revoke-access-pins"]) {
    const button = get(id);
    button.hidden = !usesPin;
    button.disabled = busy || !connected;
  }
  lock.disabled = busy || !connected || !deviceId;
  picker.disabled = busy || !devices.length;
  get("usage-device").disabled = picker.disabled;
  get("rename-device").hidden = !deviceId;
  get("device-token-controls").hidden = !deviceId;
  get("unpair").disabled = busy || !devices.find(device => device.id === deviceId)?.paired;
  get("unpair-accept").disabled = busy;
}

function chooseDevice(id) {
  if (deviceId === id) return;
  deviceId = id;
  get("assignment").value = devices.find(d => d.id === id)?.learner_id || "";
  get("device-detail").textContent = "";
  get("diagnostic-device").textContent = id || "—";
  historyLimit = 10;
  showHistory();
  hideToken();
  get("unpair-confirm").close();
  get("pair-feedback").textContent = "";
  get("pin-feedback").textContent = "";
  custom.value = "30";
  get("status").textContent = "Đang kết nối…";
  get("device-state").textContent = "Chưa có dữ liệu";
  get("countdown").textContent = "—:—";
  get("ack").textContent = "";
  showUsage([]);
  for (const id of ["apk-version", "poll-period", "last-contact"]) get(id).textContent = "—";
  get("rename-name").value = devices.find(device => device.id === id)?.name || "";
  renderStudySettings(devices.find(device => device.id === id));
  get("study-feedback").textContent = "";
}

function renderStudySettings(device) {
  get("study-enabled").checked = Boolean(device?.study_enabled);
  const banks = Object.keys(device?.study_progress || {young: {}, b1: {}});
  get("study-bank").replaceChildren(...banks.map(id => new Option(
    ({young:"Starters – Flyers", b1:"B1 Preliminary"})[id] || id, id)));
  get("study-bank").value = device?.study_bank || "young";
}

function renderStudyProgress(device) {
  const progress = device?.study_progress;
  get("study-progress").textContent = ["young", "b1"].map((key, index) => {
    const stats = progress?.[key];
    return stats?.total
      ? "Bộ " + (index + 1) + " · Đã đánh giá " + stats.seen + "/" + stats.total + " · Đã thuộc " + stats.mastered
      : "Bộ " + (index + 1) + " · Chưa có dữ liệu";
  }).join(" | ");
}

function showDevices(next) {
  if (JSON.stringify(devices) !== JSON.stringify(next)) {
    const previous = devices.find(device => device.id === deviceId);
    const studyChanged = device => device?.id !== previous?.id ||
      device?.study_bank !== previous?.study_bank || device?.study_enabled !== previous?.study_enabled;
    devices = next;
    const chosen = next.find(device => device.id === deviceId) || next[0];
    chooseDevice(chosen?.id || "");
    picker.replaceChildren();
    for (const device of devices) picker.add(new Option(device.name, device.id));
    if (!devices.length) picker.add(new Option("Chưa có thiết bị", ""));
    picker.value = deviceId;
    get("usage-device").replaceChildren(...Array.from(picker.options, option => option.cloneNode(true)));
    get("rename-name").value = chosen?.name || "";
    if (studyChanged(chosen)) renderStudySettings(chosen);
  }
  get("usage-device").value = deviceId;
  const device = devices.find(row => row.id === deviceId);
  get("device-name").textContent = device?.name || "";
  updateConnectionName(get("device-name"), device);
  renderDeviceRows();
  const indicator = get("pair-state");
  if (!device) {
    get("study-settings").hidden = true;
    get("assignment").closest("section").hidden = true;
  }
  renderStudyProgress(device);
  indicator.hidden = !device;
  indicator.classList.toggle("unpaired", !device?.paired);
  const label = device?.paired ? "Token đã dùng" : "Token chưa dùng";
  indicator.setAttribute("aria-label", label);
  indicator.title = label;

}

function showHistory() {
  const body = get("history");
  const entries = filter.value === "selected" ? history.filter(entry => entry.device === deviceId) : history;
  body.replaceChildren();
  for (const entry of entries.slice(0, historyLimit)) {
    const row = body.insertRow();
    for (const value of [format.format(entry.created * 1000), entry.name,
      entry.reason === "vocabulary" ? "Thưởng học từ vựng · " + entry.minutes + " phút" :
        entry.reason === "away" ? "Ra ngoài" :
          entry.minutes ? "Cho phép " + entry.minutes + " phút" : "Khóa ngay", states[entry.state]]) {
      const text = document.createElement("span");
      text.textContent = value;
      row.insertCell().append(text);
    }
  }
  if (!entries.length) {
    const cell = body.insertRow().insertCell();
    cell.colSpan = 4;
    cell.textContent = "Chưa có lệnh.";
  }
  get("more").hidden = entries.length <= historyLimit;
}

function showUsage(entries, commands = []) {
  const limits = new Map(commands.map(c => [c.id, c.minutes]));
  const deviceName = devices.find(d => d.id === deviceId)?.name || "";
  const snapshot = JSON.stringify([deviceId, deviceName, entries.map(e => [e, limits.get(e.source)])]);
  if (snapshot === usageSnapshot) return;
  usageSnapshot = snapshot;
  const rows = get("usage-history");
  rows.replaceChildren();
  for (const entry of entries) {
    const total = Object.values(entry.apps).reduce((sum, ms) => sum + ms, 0);
    if (!total) continue;
    const minutes = limits.get(entry.source);
    const title = rows.insertRow().insertCell();
    title.colSpan = 3;
    const runLabel = deviceName + " · " + (entry.source ? "Lượt #" + entry.source : "Cấp tại máy");
    title.className = "usage-group";
    title.textContent = runLabel + " · " +
      format.format(entry.seen * 1000) + " · Tổng " + Math.floor(total / 60000) + " phút " +
      Math.floor(total / 1000) % 60 + " giây" + (minutes ? " / " + minutes + " phút được cấp" : "") +
      (minutes && total > minutes * 60000 ? " · Vượt thời gian cấp, cần kiểm tra" : "");
    for (const [name, duration] of Object.entries(entry.apps).sort((a, b) => b[1] - a[1])) {
      const row = rows.insertRow();
      const seconds = Math.floor(duration / 1000);
      for (const value of [runLabel,
        name, Math.floor(seconds / 60) + " phút " + seconds % 60 + " giây"]) {
        const cell = row.insertCell();
        const text = document.createElement("span");
        text.textContent = value;
        cell.append(text);
      }
    }
  }
  if (!rows.rows.length) {
    const cell = rows.insertRow().insertCell();
    cell.colSpan = 3;
    cell.textContent = "Chưa có thống kê.";
  }
}

function showStatus(status) {
  const platform = status.platform === "windows" ? "Windows" : "Android";
  get("study-settings").hidden = !deviceId || platform === "Windows";
  get("assignment").closest("section").hidden = !deviceId || platform === "Windows";
  get("apk-version").textContent = status.apk_version ? platform + " " + status.apk_version : "—";
  showUsage(status.usage || [], status.history);
  get("poll-period").textContent = status.poll_seconds ? status.poll_seconds + " giây" : "Chưa có dữ liệu";
  get("last-contact").textContent = status.last_seen != null ? format.format(status.last_seen * 1000) : "Chưa có dữ liệu";
  get("status").textContent = status.interactive === false
    ? (status.online ? "Đang nghỉ" : "Lần cuối đang nghỉ")
    : status.online ? "Trực tuyến" : status.check_connection ? "Cần kiểm tra kết nối"
    : status.last_seen != null ? "Mất kết nối" : "Chưa có dữ liệu";
  get("status").classList.toggle("offline", !status.online);
  let state = "Đã khóa", seconds = 0;
  if (!status.online) state = "Chưa có dữ liệu";
  else if (status.away) state = "Ra ngoài";
  else if (status.stage === "waiting") { state = "Sẵn sàng"; seconds = status.offered * 60; }
  else if (status.stage === "running" && status.remaining > 0) {
    state = status.paused ? "Tạm dừng" : "Đang sử dụng";
    seconds = status.remaining;
  }
  get("countdown").textContent = status.away ? "—:—" : status.online
    ? String(Math.floor(seconds / 60)).padStart(2, "0") + ":" + String(seconds % 60).padStart(2, "0")
    : "—:—";
  updateConnectionName(get("device-name"), {...status, name:devices.find(d => d.id === deviceId)?.name || ""});
  get("device-state").textContent = state;
  get("device-state").title = state;
  get("device-detail").textContent = [platform, status.apk_version, get("status").textContent, state].filter(Boolean).join(" · ");
  const ack = {
    none: "", pending: "Chờ máy nhận lệnh.", applied: "Máy đã nhận lệnh.",
    expired: "Đã hủy lệnh sau 30 phút."
  };
  const text = ack[status.state] || "";
  if (get("ack").textContent !== text) get("ack").textContent = text;
}

const webappForm = get("webapp-form");
const webappUrl = get("webapp-url");
const webappFeedback = get("webapp-feedback");
let webappBusy = false;
let webappEnabled = false;
let syncing = false;

function webappError(code) {
  if (code === "busy") return "Một lần gửi thử đang chạy. Vui lòng đợi.";
  if (code === "storage_unavailable") return "Không lưu được cấu hình trên TX3.";
  if (code === "invalid_request") return "Cần URL triển khai Google Apps Script kết thúc bằng /exec.";
  if (code === "network") return "TX3 không kết nối được Google. Kiểm tra Internet và DNS.";
  if (code === "rejected") return "Google không xác nhận ghi. Kiểm tra SHEET_ID, ERROR_SECRET, giờ TX3 và phiên bản triển khai.";
  if (code === "http_404") return "Không tìm thấy Web App. Kiểm tra lại URL triển khai.";
  if (code.startsWith("http_")) return "Google trả về HTTP " + code.slice(5) + ".";
  return "Kiểm tra URL của Timer Lock Receiver và quyền truy cập Anyone.";
}

function webappButtons() {
  webappForm.querySelectorAll("button,input").forEach(el => { el.disabled = webappBusy; });
  get("webapp-sync").disabled = get("webapp-history").disabled = syncing || webappBusy || !webappEnabled;
  get("webapp-test").disabled = get("webapp-disable").disabled = webappBusy || !webappEnabled;
}

function showWebapp(info) {
  if (!info) return;
  webappEnabled = info.enabled;
  const sync = info.sync;
  syncing = Boolean(sync?.active);
  get("sync-progress").textContent = !sync ? "" : [
    syncing ? "Đang đồng bộ" : sync.skipped ? "Đồng bộ chưa đủ" : "Đã đồng bộ",
    sync.skipped ? "Chưa gửi được " + sync.skipped + " lượt" : "",
    "Thiết bị " + sync.devices + "/" + sync.total,
    "Lượt đã đối chiếu " + sync.runs + "/" + sync.available,
    sync.completed ? "Lần hoàn tất " + format.format(sync.completed * 1000) : "",
    sync.error ? "Sẽ thử lại. " + webappError(sync.error) : ""
  ].filter(Boolean).join(" · ");
  webappButtons();
  get("webapp-state").textContent = info.enabled
    ? "Đang bật · …" + info.suffix + "/exec" + (info.signed ? " · HMAC" : "")
    : info.invalid ? "Cấu hình cũ không hợp lệ" : "Chưa bật";
  const lines = [];
  if (info.tested) lines.push("Gửi thử thành công lúc " + format.format(info.tested * 1000));
  if (info.last) {
    const type = info.last.kind === "usage" ? "Thời lượng" : "Báo cáo lỗi";
    lines.push(type + " · " + format.format(info.last.at * 1000) + " · " +
      (info.last.error ? webappError(info.last.error) : "Google đã xác nhận"));
  } else if (info.enabled) lines.push("Chưa gửi báo cáo thật từ khi bật hoặc khởi động lại.");
  if (info.pending) lines.push("Đang gửi hoặc chờ thử lại.");
  get("webapp-last").textContent = lines.join(" ");
}

async function configureWebapp(action) {
  if (webappBusy) return;
  if (action === "disable" && !await confirmAction("Ngừng chuyển tiếp và xóa URL đã lưu trên dashboard?")) return;
  const manual = action === "sync" || action === "history";
  const url = action === "save" ? webappUrl.value.trim() : "";
  webappBusy = true;
  webappButtons();
  webappFeedback.textContent = manual ? "Đang yêu cầu đồng bộ…" : action === "disable" ? "Đang tắt…" : "Đang gửi thử đến Google…";
  try {
    const response = await fetch("/api/webapp", {
      method:"POST", headers:{"Content-Type":"application/json"},
      body:JSON.stringify({action, url}), signal:AbortSignal.timeout(30000)
    });
    const result = await response.json();
    if (!response.ok) {
      webappFeedback.textContent = webappError(result.error || "response");
      return;
    }
    showWebapp(result);
    if (manual) {
      webappFeedback.textContent = "Đã yêu cầu đồng bộ nền. Có thể đóng trang.";
      return;
    }
    if (action !== "test") webappUrl.value = "";
    webappFeedback.textContent = action === "disable" ? "Đã tắt chuyển tiếp." :
      action === "save" ? "Đã ghi dòng TEST và lưu URL. Không cần khởi động lại." :
      "Google đã xác nhận. Xem dòng TEST trong trang Errors.";
  } catch {
    webappFeedback.textContent = "Chưa nhận được phản hồi từ TX3. Kiểm tra lại trạng thái.";
  } finally {
    webappBusy = false;
    webappButtons();
  }
}
webappForm.onsubmit = event => { event.preventDefault(); configureWebapp("save"); };
get("webapp-sync").onclick = () => configureWebapp("sync");
get("webapp-history").onclick = () => configureWebapp("history");
get("webapp-test").onclick = () => configureWebapp("test");
get("webapp-disable").onclick = () => configureWebapp("disable");

async function refresh() {
  if (busy || refreshInProgress) return;
  refreshInProgress = true;
  const version = revision;
  try {
    const options = { cache: "no-store", signal: AbortSignal.timeout(4000) };
    const list = await fetch("/api/devices", options);
    if (!list.ok) throw new Error();
    const result = await list.json();
    if (version !== revision) return;
    showDevices(result.devices);
    if (!webappBusy) showWebapp(result.webapp);
    const wasConnected = connected;
    connected = true;
    if (!wasConnected) get("error").textContent = "";
    if (!deviceId) {
      get("status").textContent = "Chưa có thiết bị";
      return;
    }
    const [response, log] = await Promise.all([
      fetch("/api/status?device=" + encodeURIComponent(deviceId), options),
      fetch("/api/history", options)
    ]);
    if (!response.ok) throw new Error();
    const status = await response.json();
    if (version === revision) showStatus(status);
    if (log.ok) {
      const result = await log.json();
      if (version === revision && JSON.stringify(history) !== JSON.stringify(result.history)) {
        history = result.history;
        showHistory();
      }
    }
  } catch {
    if (version !== revision) return;
    connected = false;
    get("status").textContent = "Mất kết nối";
    get("status").classList.add("offline");
    get("device-state").textContent = "Chưa có dữ liệu";
  get("countdown").textContent = "—:—";
  } finally {
    refreshInProgress = false;
    updateControls();
  }
}

async function command(minutes) {
  if (busy || !connected || !deviceId) return;
  busy = true;
  revision++;
  updateControls();
  get("error").textContent = "";
  try {
    const response = await fetch("/api/command", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ minutes, device: deviceId }), signal: AbortSignal.timeout(8000)
    });
    if (!response.ok) throw new Error();
    get("ack").textContent = "Chờ máy nhận lệnh.";
  } catch {
    get("error").textContent = "Chưa rõ lệnh đã lưu. Kiểm tra trước khi gửi lại.";
  } finally {
    busy = false;
    updateControls();
    refresh();
  }
}

async function manageAccessPins(kind, minutes = 0) {
  if (busy || !connected || !pinDevice()) return;
  const feedback = get("pin-feedback");
  feedback.textContent = "";
  busy = true;
  revision++;
  updateControls();
  try {
    const response = await fetch("/api/access-pins", {
      method: "POST", headers: {"Content-Type": "application/json"},
      body: JSON.stringify({device: deviceId, kind, minutes}),
      signal: AbortSignal.timeout(8000), cache: "no-store"
    });
    if (!response.ok) throw new Error("request_failed");
    const result = await response.json();
    if (result.error === "too_many_codes") {
      feedback.textContent = "Đã đạt giới hạn PIN chưa dùng.";
      return;
    }
    if (kind === "revoke") {
      feedback.textContent = "Đã thu hồi PIN chưa dùng.";
      return;
    }
    const list = get("access-pin-list");
    list.replaceChildren(...result.codes.map(pin => {
      const row = document.createElement("li");
      const code = document.createElement("code");
      code.textContent = pin;
      row.append(code);
      return row;
    }));
    get("access-pin-detail").textContent = kind === "away"
      ? "Ra ngoài · Dùng một lần" : minutes + " phút mỗi mã · Dùng một lần";
    get("access-pin-dialog").showModal();
  } catch {
    feedback.textContent = "Chưa rõ yêu cầu đã lưu. Kiểm tra trước khi tạo lại.";
  } finally {
    busy = false;
    updateControls();
    refresh();
  }
}

async function manage(path, body, creating) {
  if (busy) return;
  busy = true;
  revision++;
  updateControls();
  const feedback = get("device-feedback");
  try {
    const response = await fetch(path, {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body), signal: AbortSignal.timeout(8000)
    });
    if (!response.ok) {
      feedback.textContent = response.status === 400
        ? "Tên hoặc token sai hay đã dùng."
        : "Chưa lưu được thay đổi.";
      return;
    }
    const device = await response.json();
    if (creating) {
      showDevices([...devices, device]);
      chooseDevice(device.id);
      picker.value = deviceId;
      get("usage-device").value = deviceId;
      get("add-device").reset();
      setInputVisible(false);
      feedback.textContent = "Đã tạo máy. Nhập token vào Timer Lock trên thiết bị.";
    } else {
      showDevices(devices.map(row => row.id === device.id ? device : row));
      feedback.textContent = "Đã lưu tên.";
    }
  } catch {
    feedback.textContent = "Chưa có xác nhận lưu.";
  } finally {
    busy = false;
    updateControls();
    refresh();
  }
}

function hideToken() {
  get("device-token").textContent = "";
  get("device-token").hidden = true;
  get("view-token").textContent = "Xem token";
  get("view-token").setAttribute("aria-expanded", "false");
}

function setInputVisible(visible) {
  get("new-token").type = visible ? "text" : "password";
  get("toggle-token").textContent = visible ? "Ẩn" : "Hiện";
  get("toggle-token").setAttribute("aria-pressed", String(visible));
}

get("toggle-token").addEventListener("click", () => setInputVisible(get("new-token").type === "password"));
get("reload").addEventListener("click", refresh);
filter.addEventListener("change", () => { historyLimit = 10; showHistory(); });
get("view-token").addEventListener("click", async () => {
  if (!get("device-token").hidden) { hideToken(); return; }
  const target = deviceId;
  if (!target) return;
  try {
    const response = await fetch("/api/device-token", {method: "POST",
      headers: {"Content-Type": "application/json"}, body: JSON.stringify({device: target})});
    if (!response.ok) throw new Error();
    const result = await response.json();
    if (target !== deviceId) return;
    get("device-token").textContent = result.token;
    get("device-token").hidden = false;
    get("view-token").textContent = "Ẩn token";
    get("view-token").setAttribute("aria-expanded", "true");
  } catch {
    if (target === deviceId) get("pair-feedback").textContent = "Không lấy được token.";
  }
});
get("unpair").addEventListener("click", () => { get("unpair-confirm").showModal(); });
get("unpair-cancel").addEventListener("click", () => { get("unpair-confirm").close(); });
get("unpair-accept").addEventListener("click", async () => {
  if (busy || !deviceId) return;
  busy = true;
  revision++;
  updateControls();
  try {
    const response = await fetch("/api/device-unpair", {method: "POST",
      headers: {"Content-Type": "application/json"}, body: JSON.stringify({device: deviceId}),
      signal: AbortSignal.timeout(8000)});
    if (!response.ok) throw new Error();
    const device = await response.json();
    showDevices(devices.map(row => row.id === device.id ? device : row));
    get("unpair-confirm").close();
    get("pair-feedback").textContent = "Đã gỡ kết nối. Token dùng lại được.";
  } catch {
    get("pair-feedback").textContent = "Chưa xác nhận gỡ kết nối.";
  } finally {
    busy = false;
    updateControls();
    refresh();
  }
});

get("usage-device").addEventListener("change", event => {
  picker.value = event.target.value;
  picker.dispatchEvent(new Event("change"));
});
get("study-form").addEventListener("submit", async event => {
  event.preventDefault();
  if (!deviceId || busy) return;
  const device = deviceId;
  const enabled = get("study-enabled").checked;
  const bank = get("study-bank").value;
  const feedback = get("study-feedback");
  busy = true;
  try {
    const response = await fetch("/api/study-config", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({device, enabled, bank}), signal: AbortSignal.timeout(8000)
    });
    if (!response.ok) throw new Error();
    feedback.textContent = "Đã lưu";
  } catch {
    feedback.textContent = "Không lưu được";
  } finally {
    busy = false;
    refresh();
  }
});
picker.addEventListener("change", () => {
  revision++;
  chooseDevice(picker.value);
  renderAssignment();
  showDevices(devices);
  updateControls();
  refresh();
});
get("add-device").addEventListener("submit", event => {
  event.preventDefault();
  manage("/api/devices", {name: get("new-name").value, token: get("new-token").value}, true);
});
get("rename-device").addEventListener("submit", event => {
  event.preventDefault();
  if (deviceId) manage("/api/device-name", {device: deviceId, name: get("rename-name").value}, false);
});

for (const [id, step] of [["minus", -15], ["plus", 15]]) {
  get(id).onclick = () => {
    custom.value = Math.max(1, Math.min(60, (Number.isInteger(custom.valueAsNumber) ? custom.valueAsNumber : 30) + step));
    updateControls();
  };
}
custom.addEventListener("input", updateControls);
get("grant-form").addEventListener("submit", event => {
  event.preventDefault();
  if (send.disabled) return;
  if (pinDevice()) manageAccessPins("timed", minutesSelected());
  else command(minutesSelected());
});
get("issue-away-pin").addEventListener("click", () => manageAccessPins("away"));
get("access-pin-dialog").addEventListener("close", () => {
  get("access-pin-list").replaceChildren();
  get("send").focus();
});
const revokePinDialog = get("revoke-pin-dialog");
get("revoke-access-pins").addEventListener("click", () => {
  revokePinDialog.returnValue = "cancel";
  revokePinDialog.showModal();
});
revokePinDialog.addEventListener("close", () => {
  if (revokePinDialog.returnValue === "revoke") manageAccessPins("revoke");
});
lock.addEventListener("click", () => command(0));
get("more").addEventListener("click", () => { historyLimit += 10; showHistory(); });
showHistory();
updateControls();
refresh();
setInterval(refresh, 3000);

const updateCheck = get("check-server-update");
const updatePrepare = get("prepare-server-update");
const updateDialog = get("confirm-server-update");
const updateInstall = get("install-server-update");
const updateStatus = get("server-update-status");
let updateBusy = false;
let updateRequest = false;

function showUpdate(result) {
  get("server-version").textContent = result.version || "—";
  updateBusy = result.state === "working";
  updateCheck.disabled = updateBusy || result.state === "disabled";
  updatePrepare.hidden = result.state !== "available";
  updateStatus.textContent = result.state === "disabled"
    ? "Chưa cấu hình khóa xác minh cập nhật."
    : (result.message || "");
}

async function refreshUpdate() {
  if (updateRequest) return;
  updateRequest = true;
  try {
    const response = await fetch("/api/update", { cache: "no-store", signal: AbortSignal.timeout(4000) });
    if (!response.ok) throw new Error();
    showUpdate(await response.json());
  } catch {
    get("server-version").textContent = "Chưa xác định";
    updateStatus.textContent = updateBusy ? "Đang chờ máy chủ khởi động lại…" : "Chưa đọc được trạng thái cập nhật.";
  } finally {
    updateRequest = false;
  }
}

async function submitUpdate(action) {
  if (updateBusy || updateRequest) return;
  updateRequest = true;
  updateCheck.disabled = true;
  updatePrepare.hidden = true;
  updateStatus.textContent = "Đang gửi yêu cầu…";
  try {
    const response = await fetch("/api/update-" + action, {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: "{}", signal: AbortSignal.timeout(4000)
    });
    const result = await response.json();
    if (!result.state) throw new Error();
    showUpdate(result);
  } catch {
    updateStatus.textContent = "Chưa xác nhận yêu cầu cập nhật.";
    updateCheck.disabled = false;
  } finally {
    updateRequest = false;
  }
}

updateCheck.addEventListener("click", () => submitUpdate("check"));
updatePrepare.addEventListener("click", () => updateDialog.showModal());
get("cancel-server-update").addEventListener("click", () => updateDialog.close());
updateInstall.addEventListener("click", () => {
  updateDialog.close();
  submitUpdate("install");
});
refreshUpdate();
setInterval(refreshUpdate, 3000);

// Presentation only: keep existing nodes, handlers and polling intact.
(() => {
  const themes = ["blue", "indigo", "warm"], modes = ["system", "light", "dark"];
  const theme = get("ui-theme"), mode = get("ui-mode");
  function read(key, allowed, fallback) {
    try { const value = localStorage.getItem(key); return allowed.includes(value) ? value : fallback; }
    catch { return fallback; }
  }
  function apply() {
    document.body.dataset.theme = theme.value;
    document.body.dataset.mode = mode.value;
    document.querySelectorAll("[data-mode-value]").forEach(button =>
      button.setAttribute("aria-pressed", String(button.dataset.modeValue === mode.value)));
    try { localStorage.setItem("rtl.theme", theme.value); localStorage.setItem("rtl.mode", mode.value); } catch {}
  }
  theme.value = read("rtl.theme", themes, "blue");
  mode.value = read("rtl.mode", modes, "system");
  theme.addEventListener("change", apply);
  mode.addEventListener("change", apply);
  document.querySelectorAll("[data-mode-value]").forEach(button => button.onclick = () => {
    mode.value = button.dataset.modeValue; apply();
  });
  apply();
  const buttons = [...document.querySelectorAll("[data-page]")];
  const panels = [...document.querySelectorAll("[data-panel]")];
  function show(page) {
    for (const button of buttons) {
      if (button.dataset.page === page) button.setAttribute("aria-current", "page");
      else button.removeAttribute("aria-current");
    }
    for (const panel of panels) panel.classList.toggle("page-inactive", panel.dataset.panel !== page);
    if (page !== "devices") hideToken();
    get("page-title").textContent = buttons.find(button => button.dataset.page === page).textContent;
    document.querySelector(".command-header").hidden = page !== "overview";
    if (page === "devices" || page === "learning") loadProfiles().catch(() => {
      get(page === "devices" ? "assigned" : "profile-status").textContent = "Mất kết nối";
    });
  }
  buttons.forEach(button => button.addEventListener("click", () => show(button.dataset.page)));
  show("overview");
})();

const learner = get("learner"), assignment = get("assignment");
let profiles = [];
let profileRevision = 0;
async function profileRequest(action, fields = {}) {
  const response = await fetch("/api/profiles", {
    method: "POST", headers: {"Content-Type": "application/json"},
    body: JSON.stringify({action, ...fields}), signal: AbortSignal.timeout(15000)
  });
  const result = await response.json();
  if (!response.ok) throw Error(result.error || "invalid_request");
  return result;
}

async function renderProfile() {
  const p = profiles.find(row => row.id === learner.value);
  get("stats").replaceChildren();
  get("wallet").textContent = p ? [
    "Khả dụng " + p.balance + " phút", "Hôm nay " + p.used + "/30 phút"
  ].join(" · ") : "Chưa có dữ liệu";
  const source = get("migration-device"), previousSource = source.value;
  source.replaceChildren(...devices.filter(d => d.platform !== "windows").map(d => new Option(d.name, d.id)));
  if ([...source.options].some(o => o.value === previousSource)) source.value = previousSource;
  get("profile-devices").textContent = p?.devices.map(id => devices.find(d => d.id === id)?.name || id).join(" · ") || "Chưa có thiết bị";
  get("profile-bank").disabled = get("save-bank").disabled = !p;
  get("profile-bank").value = p?.bank || "young";
  if (!p) return;
  const stats = await profileRequest("stats", {learner_id:p.id});
  if (p.id !== learner.value) return;
  const labels = {all:"Toàn bộ", young:"Starters – Flyers", b1:"B1 Preliminary",
    starters:"Starters", movers:"Movers", flyers:"Flyers"};
  get("stats").replaceChildren();
  for (const [key, row] of Object.entries(stats)) {
    const tr = get("stats").insertRow();
    tr.insertCell().textContent = labels[key] || key;
    for (const field of ["total","seen","unseen","weak","learning","mastered","due"])
      tr.insertCell().textContent = row[field];
  }
}

async function loadProfiles(preferred) {
  const request = ++profileRevision;
  assignment.disabled = learner.disabled = true;
  let rows;
  try {
    rows = await profileRequest("list");
  } finally {
    if (request === profileRevision) {
      learner.disabled = false;
      assignment.disabled = false;
    }
  }
  if (request !== profileRevision) return;
  profiles = rows;
  renderDeviceRows();
  renderProfileRows();
  const selected = learner.value;
  const current = profiles.find(p => p.devices.includes(deviceId))?.id;
  for (const node of [assignment, learner]) {
    node.replaceChildren(...profiles.map(p => new Option(p.name, p.id)));
    node.value = node === learner ? (profiles.some(p => p.id === preferred) ? preferred : profiles.some(p => p.id === selected) ? selected : profiles[0]?.id || "") : current || "";
  }
  assignment.add(new Option("Chưa có dữ liệu", ""), 0);
  assignment.value = current || "";
  renderAssignment();
  await renderProfile();
}
learner.onchange = () => renderProfile().catch(() => get("profile-status").textContent = "Mất kết nối");
for (const action of ["create","rename","assign","migrate","export","import"]) {
  const button = get(action);
  button.onclick = async () => {
    const deviceAction = ["assign","migrate"].includes(action);
    if (deviceAction ? assignment.disabled : learner.disabled) return;
    const feedback = get(deviceAction ? "assigned" : "profile-status");
    const learner_id = (deviceAction ? assignment : learner).value;
    const target = profiles.find(p => p.id === learner_id)?.name;
    const fields = {learner_id, device:deviceId, name:get("learner-name").value};
    button.disabled = true;
    feedback.textContent = "";
    try {
      if (action === "export") {
        const format = get("format").value;
        const result = await profileRequest(action, {...fields, format, scope:get("scope").value});
        const link = document.createElement("a");
        link.href = URL.createObjectURL(new Blob([format === "JSON" ? JSON.stringify(result) : result.text]));
        link.download = "learning." + format.toLowerCase();
        link.click();
        setTimeout(() => URL.revokeObjectURL(link.href), 1000);
        return;
      }
      if (action === "import") {
        const file = get("file").files[0];
        if (!file || file.size > 8380000) throw Error();
        fields.data = JSON.parse(await file.text());
        const preview = await profileRequest("preview", fields);
        if (!await confirmAction("Nhập dữ liệu · " + target + "\nTổng số từ · " + preview.words)) return;
        fields.confirm = true;
      }
      if (action === "assign" && !await confirmAction("Gán thiết bị · " + picker.selectedOptions[0].text + " → " +
          (target || "Chưa có dữ liệu"))) return;
      if (action === "migrate") {
        if (!await confirmAction("Nhập dữ liệu · " + picker.selectedOptions[0].text + " → " + target)) return;
        fields.confirm = true;
      }
      const result = await profileRequest(action, fields);
      if (action === "assign") await refresh();
      await loadProfiles(deviceAction ? undefined : result.id || learner_id);
      feedback.textContent = "Đã lưu";
    } catch (error) {
      feedback.textContent = ({device_pending:"Chờ máy nhận lệnh",device_locked_required:"Cần khóa thiết bị",device_offline:"Mất kết nối",storage_unavailable:"Không lưu được dữ liệu",device_not_found:"Chưa có thiết bị"})[error.message] || "Không lưu được";
    } finally {
      button.disabled = false;
    }
  };
}

function renderAssignment() {
  const p = profiles.find(row => row.devices.includes(deviceId));
  get("current-profile").textContent = "Hồ sơ hiện tại: " + (p?.name || "Chưa có dữ liệu");
}
get("save-bank").onclick = async () => {
  const id = learner.value, button = get("save-bank");
  button.disabled = true;
  try {
    await profileRequest("bank", {learner_id:id, bank:get("profile-bank").value});
    await loadProfiles(id);
    get("profile-status").textContent = "Đã lưu";
  } catch { get("profile-status").textContent = "Không lưu được"; }
  finally { button.disabled = !learner.value; }
};

// RC2 V5: separate management tables, using the original authenticated API.
function updateConnectionName(node, device) {
  const state = device?.online ? "online" : device?.last_seen != null ? "offline" : "unknown";
  const description = {online:"Trực tuyến", offline:"Ngoại tuyến", unknown:"Chưa có dữ liệu"}[state];
  node.className = "connection-" + state;
  node.title = (device?.name || "") + " · " + description;
  node.setAttribute("aria-label", node.title);
}
function iconButton(symbol, label, callback) {
  const button = document.createElement("button");
  button.type = "button";
  button.className = "icon-button";
  button.textContent = symbol;
  button.title = label;
  button.setAttribute("aria-label", label);
  button.onclick = callback;
  return button;
}
function actionDialog({title, message="", value=null, readonly=false, action="Xác nhận", danger=false}) {
  const dialog = get("action-dialog"), input = get("action-value"), ok = get("action-ok");
  if (dialog.open) return Promise.resolve(null);
  return new Promise(resolve => {
    const opener = document.activeElement;
    get("action-title").textContent = title;
    get("action-message").textContent = message;
    get("action-message").hidden = !message;
    input.hidden = value === null;
    input.required = value !== null && !readonly;
    input.readOnly = readonly;
    input.maxLength = readonly ? 128 : 32;
    input.value = value ?? "";
    input.setAttribute("aria-label", title);
    ok.textContent = action;
    ok.className = danger ? "danger" : "primary";
    dialog.returnValue = "";
    dialog.onclose = () => {
      const result = dialog.returnValue === "ok" ? input.hidden ? true : input.value.trim() : null;
      input.value = "";
      if (opener?.isConnected) opener.focus();
      resolve(result);
    };
    dialog.showModal();
    if (!input.hidden) { input.focus(); input.select(); }
    else dialog.querySelector("[value=cancel]").focus();
  });
}
async function confirmAction(message) {
  return Boolean(await actionDialog({title:"Xác nhận", message}));
}
async function postDevice(path, body) {
  const response = await fetch(path, {method:"POST", headers:{"Content-Type":"application/json"},
    body:JSON.stringify(body), signal:AbortSignal.timeout(8000)});
  if (!response.ok) throw Error();
  return response.json();
}
let deviceRowsSnapshot = "";
function renderDeviceRows() {
  const tbody = get("device-rows");
  if (!tbody || typeof profiles === "undefined") return;
  const data = devices.map(d => [d.id,d.name,d.paired,d.platform,d.online,d.last_seen != null,d.learner_id,d.study_enabled,d.study_bank]);
  const snapshot = JSON.stringify([data, profiles.map(p => [p.id,p.name,p.devices])]);
  if (snapshot === deviceRowsSnapshot) return;
  deviceRowsSnapshot = snapshot;
  tbody.replaceChildren();
  const note = get("table-feedback");
  for (const d of devices) {
    const tr = tbody.insertRow(), name = document.createElement("strong");
    name.textContent = d.name;
    updateConnectionName(name, d);
    const wrap = document.createElement("div"); wrap.className = "inline-actions";
    wrap.append(name, iconButton("✎","Đổi tên", async () => {
      const value = await actionDialog({title:"Đổi tên", value:d.name, action:"Lưu"});
      if (!value) return;
      try {
        await postDevice("/api/device-name",{device:d.id,name:value});
        note.textContent = "Đã lưu"; await refresh();
      } catch { note.textContent = "Không lưu được"; }
    }));
    tr.insertCell().append(wrap);
    const tokenWrap = document.createElement("div"); tokenWrap.className = "inline-actions token-actions";
    const masked = document.createElement("code"); masked.textContent = "••••••••";
    tokenWrap.append(masked,iconButton("⧉","Sao chép",async () => {
      try {
        const {token} = await postDevice("/api/device-token",{device:d.id});
        try { await navigator.clipboard.writeText(token); note.textContent = "✓ Sao chép"; }
        catch { await actionDialog({title:"Token", value:token, readonly:true, action:"Đóng"}); }
      } catch { note.textContent = "Không lấy được token."; }
    }));
    const unlink = iconButton("⨯","Hủy ghép nối",async () => {
      if (!await actionDialog({title:"Hủy ghép nối",message:"Hủy ghép nối "+d.name+"? Lệnh chờ sẽ bị hủy. Có thể dùng lại token.",danger:true})) return;
      try {
        await postDevice("/api/device-unpair",{device:d.id});
        note.textContent = "Đã lưu"; await refresh();
      } catch { note.textContent = "Không lưu được"; }
    });
    unlink.disabled = !d.paired; unlink.classList.add("danger"); tokenWrap.append(unlink);
    tr.insertCell().append(tokenWrap);
    const pairing = tr.insertCell();
    pairing.textContent = d.paired ? "✓" : "–";
    pairing.title = d.paired ? "Token đã dùng" : "Token chưa dùng";
    pairing.setAttribute("aria-label", pairing.title);
    const profile = tr.insertCell();
    if (d.platform === "windows") { profile.textContent = "—"; continue; }
    const select = document.createElement("select");
    select.setAttribute("aria-label", "Hồ sơ · "+d.name);
    select.append(new Option("—",""), ...profiles.map(p => new Option(p.name,p.id)));
    const previous = profiles.find(p=>p.devices.includes(d.id))?.id || d.learner_id || "";
    select.value = previous;
    select.onchange = async () => {
      select.disabled = true;
      try {
        await profileRequest("assign",{learner_id:select.value,device:d.id});
        note.textContent = "Đã lưu"; await loadProfiles(); await refresh();
      } catch { select.value = previous; note.textContent = "Không lưu được"; }
      finally { select.disabled = false; }
    };
    profile.append(select);
    const enable = document.createElement("input"); enable.type="checkbox"; enable.checked=Boolean(d.study_enabled);
    const label = document.createElement("label"); label.className="study-toggle"; label.append(enable," Học tập");
    enable.onchange = async () => {
      enable.disabled = true;
      try {
        await postDevice("/api/study-config",{device:d.id,enabled:enable.checked,bank:d.study_bank || "young"});
        note.textContent = "Đã lưu"; await refresh();
      } catch { enable.checked = !enable.checked; note.textContent = "Không lưu được"; }
      finally { enable.disabled=false; }
    };
    profile.append(label);
  }
  if (!devices.length) { const cell=tbody.insertRow().insertCell(); cell.colSpan=4; cell.textContent="Chưa có thiết bị"; }
}
function renderProfileRows() {
  const body = get("profile-rows"); body.replaceChildren();
  for (const p of profiles) {
    const row = body.insertRow(), wrap=document.createElement("div"), name=document.createElement("span");
    wrap.className="inline-actions"; name.textContent=p.name; name.title=p.name;
    wrap.append(name,iconButton("✎","Đổi tên",async () => {
      const value=await actionDialog({title:"Đổi tên",value:p.name,action:"Lưu"});
      if(!value)return;
      try { await profileRequest("rename",{learner_id:p.id,name:value}); await loadProfiles(p.id); get("profile-status").textContent="Đã lưu"; }
      catch { get("profile-status").textContent="Không lưu được"; }
    }));
    row.insertCell().append(wrap);
    row.insertCell().textContent=p.devices.map(id=>devices.find(d=>d.id===id)?.name || id).join(", ") || "—";
    row.insertCell().textContent=({young:"Starters – Flyers",b1:"B1 Preliminary"})[p.bank] || p.bank;
    row.insertCell().textContent=p.mastered ?? "—";
  }
}
get("profile-bank").onchange=()=>get("save-bank").click();
get("migrate-profile").onclick=async () => {
  const source=get("migration-device"), target=profiles.find(p=>p.id===learner.value);
  if(!source.value||!target)return;
  if(!await confirmAction("Nhập dữ liệu · "+source.selectedOptions[0].text+" → "+target.name))return;
  try {
    await profileRequest("migrate",{learner_id:target.id,device:source.value,confirm:true});
    await loadProfiles(target.id); get("profile-status").textContent="Đã lưu";
  } catch { get("profile-status").textContent="Không lưu được"; }
};
