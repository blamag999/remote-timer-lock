"use strict";
const element = id => document.getElementById(id);
let token = "";
let busy = false;
let online = false;
let epoch = 0;
const grantButtons = document.querySelectorAll("[data-minutes], #custom button");

function updateControls() {
  grantButtons.forEach(button => { button.disabled = !online || busy; });
  element("lock").disabled = busy;
}

async function request(path, body) {
  const headers = { Authorization: "Bearer " + token };
  const options = { headers, cache: "no-store", signal: AbortSignal.timeout(8000) };
  if (body) {
    headers["Content-Type"] = "application/json";
    options.method = "POST";
    options.body = JSON.stringify(body);
  }
  const response = await fetch(path, options);
  if (response.status === 401) throw new Error("Mã quản trị không hợp lệ.");
  if (response.status === 409) throw new Error("Máy tính bảng đang ngoại tuyến.");
  if (!response.ok) throw new Error("Máy chủ không xử lý được yêu cầu.");
  return response.json();
}

async function refresh() {
  if (!token || busy) return;
  const version = ++epoch;
  try {
    const status = await request("/api/status");
    if (version !== epoch) return;
    online = status.online;
    element("panel").hidden = false;
    element("login").hidden = true;
    element("status").textContent = online ? "Trực tuyến" : "Ngoại tuyến";
    const seconds = status.remaining;
    element("remaining").textContent = seconds === null ? "—" : seconds === 0 ? "Đã khóa" :
      Math.floor(seconds / 60) + ":" + String(seconds % 60).padStart(2, "0");
    const states = { pending: "Đang chờ thiết bị áp dụng", applied: "Thiết bị đã xác nhận áp dụng",
      expired: "Lệnh hết hiệu lực trước khi có xác nhận", none: "" };
    element("ack").textContent = states[status.state];
  } catch (error) {
    if (version !== epoch) return;
    online = false;
    element("status").textContent = "Không kết nối được máy chủ";
    element("remaining").textContent = "—";
    element("error").textContent = error.message;
  } finally {
    updateControls();
  }
}

async function command(minutes) {
  if (busy) return;
  busy = true;
  epoch++;
  updateControls();
  element("error").textContent = "";
  try {
    await request("/api/command", { minutes });
    element("ack").textContent = "Đang chờ thiết bị áp dụng";
  } catch (error) {
    element("error").textContent = error.message;
  } finally {
    busy = false;
    await refresh();
  }
}

element("login").addEventListener("submit", event => {
  event.preventDefault();
  token = element("token").value.trim();
  element("token").value = "";
  element("error").textContent = "";
  refresh();
});
element("lock").addEventListener("click", () => command(0));
element("custom").addEventListener("submit", event => {
  event.preventDefault();
  command(Number(element("minutes").value));
});
grantButtons.forEach(button => {
  if (button.dataset.minutes) button.addEventListener("click", () => command(Number(button.dataset.minutes)));
});
setInterval(refresh, 3000);
