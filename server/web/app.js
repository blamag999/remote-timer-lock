"use strict";
const get = id => document.getElementById(id);
const presets = [...document.querySelectorAll("[data-grant]")];
const custom = get("minutes");
const send = get("send");
const lock = get("lock");
const picker = get("device-picker");
const measure = document.createElement("canvas").getContext("2d");
const filter = get("history-filter");
const format = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit"
});
const states = {
  pending: "Đang chờ máy kết nối", waiting: "Đã nhận · Chờ bắt đầu",
  running: "Đang sử dụng", ended: "Đã hết giờ", locked: "Đã khóa",
  closed: "Đã kết thúc lượt", replaced: "Đã được thay thế",
  cancelled: "Đã hủy do lệnh khóa", expired: "Không gửi được · Đã hủy",
  unpaired: "Đã hủy do gỡ kết nối"
};
let selected = "";
let busy = false;
let connected = false;
let refreshInProgress = false;
let revision = 0;
let history = [];
let historyLimit = 10;
let devices = [];
let deviceId = "";

function minutesSelected() {
  return selected === "custom" ? custom.valueAsNumber : Number(selected);
}

function updateControls() {
  const value = minutesSelected();
  presets.forEach(button => button.setAttribute("aria-pressed", String(selected === button.dataset.grant)));
  custom.classList.toggle("selected", selected === "custom");
  send.disabled = busy || !connected || !deviceId || !Number.isInteger(value) || value < 1 || value > 1440;
  lock.disabled = busy || !connected || !deviceId;
  picker.disabled = busy || !devices.length;
  get("rename-device").hidden = !deviceId;
  get("device-token-controls").hidden = !deviceId;
  get("unpair").disabled = busy || !devices.find(device => device.id === deviceId)?.paired;
  get("unpair-accept").disabled = busy;
}

function chooseDevice(id) {
  if (deviceId === id) return;
  deviceId = id;
  historyLimit = 10;
  showHistory();
  hideToken();
  get("unpair-confirm").hidden = true;
  get("pair-feedback").textContent = "";
  selected = "";
  custom.value = "";
  get("status").textContent = "Đang kết nối…";
  get("device-state").textContent = "Chưa nhận được trạng thái";
  get("ack").textContent = "";
  get("rename-name").value = devices.find(device => device.id === id)?.name || "";
}

function showDevices(next) {
  if (JSON.stringify(devices) !== JSON.stringify(next)) {
    devices = next;
    const chosen = next.find(device => device.id === deviceId) || next[0];
    chooseDevice(chosen?.id || "");
    picker.replaceChildren();
    for (const device of devices) picker.add(new Option(device.name, device.id));
    if (!devices.length) picker.add(new Option("Chưa có máy", ""));
    picker.value = deviceId;
    get("rename-name").value = chosen?.name || "";
  }
  const device = devices.find(row => row.id === deviceId);
  get("device-name").textContent = device?.name || "";
  const indicator = get("pair-state");
  indicator.hidden = !device;
  indicator.classList.toggle("unpaired", !device?.paired);
  const label = device?.paired ? "Token đã dùng" : "Token chưa dùng";
  indicator.setAttribute("aria-label", label);
  indicator.title = label;
  const font = getComputedStyle(picker);
  measure.font = font.fontSize + " " + font.fontFamily;
  picker.style.width = Math.ceil(measure.measureText(device?.name || "Chưa có máy").width + 42) + "px";
}

function showHistory() {
  const body = get("history");
  const entries = filter.value === "selected" ? history.filter(entry => entry.device === deviceId) : history;
  body.replaceChildren();
  for (const entry of entries.slice(0, historyLimit)) {
    const row = body.insertRow();
    for (const value of [format.format(entry.created * 1000), entry.name,
      entry.minutes ? "Cho phép " + entry.minutes + " phút" : "Khóa ngay", states[entry.state]]) {
      row.insertCell().textContent = value;
    }
  }
  if (!entries.length) {
    const cell = body.insertRow().insertCell();
    cell.colSpan = 4;
    cell.textContent = "Chưa có lệnh trong 30 ngày.";
  }
  get("more").hidden = entries.length <= historyLimit;
}

function showStatus(status) {
  get("status").textContent = status.online ? "Trực tuyến" : "Ngoại tuyến";
  get("status").classList.toggle("offline", !status.online);
  let state = "Máy đang khóa";
  if (!status.online) state = "Chưa nhận được trạng thái";
  else if (status.stage === "waiting") state = status.offered + " phút · Chờ bắt đầu";
  else if (status.stage === "running" && status.remaining > 0) {
    state = Math.floor(status.remaining / 60) + ":" + String(status.remaining % 60).padStart(2, "0") + " còn lại";
  }
  get("device-state").textContent = state;
  const ack = {
    none: "", pending: "Đang chờ máy nhận lệnh.", applied: "Máy đã xác nhận nhận lệnh.",
    expired: "Không gửi được lệnh trong 30 phút. Lệnh đã hủy."
  };
  const text = ack[status.state] || "";
  if (get("ack").textContent !== text) get("ack").textContent = text;
}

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
    get("status").textContent = "Mất kết nối máy chủ";
    get("status").classList.add("offline");
    get("device-state").textContent = "Chưa nhận được trạng thái";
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
    get("ack").textContent = "Đang chờ máy nhận lệnh.";
  } catch {
    get("error").textContent = "Không nhận được xác nhận lưu lệnh từ máy chủ. Kiểm tra trạng thái trước khi gửi lại.";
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
        ? "Tên hoặc token không hợp lệ, hoặc đã được dùng. Chọn giá trị khác."
        : "Máy chủ chưa lưu được thay đổi.";
      return;
    }
    const device = await response.json();
    if (creating) {
      showDevices([...devices, device]);
      chooseDevice(device.id);
      picker.value = deviceId;
      get("add-device").reset();
      setInputVisible(false);
      feedback.textContent = "Đã tạo thiết bị. Dùng token bạn vừa đặt trong APK.";
    } else {
      showDevices(devices.map(row => row.id === device.id ? device : row));
      feedback.textContent = "Đã lưu tên thiết bị.";
    }
  } catch {
    feedback.textContent = "Không nhận được xác nhận lưu từ máy chủ.";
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
    if (target === deviceId) get("pair-feedback").textContent = "Không lấy được token từ máy chủ.";
  }
});
get("unpair").addEventListener("click", () => { get("unpair-confirm").hidden = false; });
get("unpair-cancel").addEventListener("click", () => { get("unpair-confirm").hidden = true; });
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
    get("unpair-confirm").hidden = true;
    get("pair-feedback").textContent = "Đã gỡ kết nối. Có thể dùng lại token để ghép máy.";
  } catch {
    get("pair-feedback").textContent = "Không nhận được xác nhận gỡ kết nối.";
  } finally {
    busy = false;
    updateControls();
    refresh();
  }
});

picker.addEventListener("change", () => {
  revision++;
  chooseDevice(picker.value);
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

presets.forEach(button => button.addEventListener("click", () => {
  selected = button.dataset.grant;
  custom.value = "";
  updateControls();
}));
function selectCustom() {
  selected = "custom";
  updateControls();
}
custom.addEventListener("focus", selectCustom);
custom.addEventListener("input", selectCustom);
get("grant-form").addEventListener("submit", event => {
  event.preventDefault();
  if (!send.disabled) command(minutesSelected());
});
lock.addEventListener("click", () => command(0));
get("more").addEventListener("click", () => { historyLimit += 10; showHistory(); });
showHistory();
updateControls();
refresh();
setInterval(refresh, 3000);
