"use strict";

(() => {
  const el = id => document.getElementById(id);
  const now = () => Math.floor(Date.now() / 1000);
  const time = new Intl.DateTimeFormat("vi-VN", { dateStyle: "short", timeStyle: "medium" });
  const devices = new Map([
    ["fire-room", { name: "Fire phòng khách", token: "mau-phong-khach", paired: true,
      online: true, apk: "2.0.2", period: 30, last: now(), stage: "locked" }],
    ["fire-study", { name: "Fire phòng học", token: "mau-phong-hoc", paired: true,
      online: false, apk: "2.0.1", period: null, last: now() - 300, stage: "locked" }]
  ]);
  const history = [
    { created: now() - 1800, device: "fire-room", name: "Fire phòng khách", minutes: 30, state: "ended" },
    { created: now() - 3600, device: "fire-study", name: "Fire phòng học", minutes: 0, state: "locked" }
  ];
  let sequence = 0;
  const publicDevice = (id, row) => ({ id, name: row.name, paired: row.paired });
  const reply = (body, status = 200) => new Response(JSON.stringify(body), {
    status, headers: { "Content-Type": "application/json" }
  });

  // The production dashboard uses this in-memory API only while viewing the mockup.
  window.fetch = async (path, options = {}) => {
    const url = new URL(path, location.href);
    const route = url.pathname;
    const body = JSON.parse(options.body || "{}");
    const id = url.searchParams.get("device") || body.device;
    const row = devices.get(id);
    if (route === "/api/devices" && options.method !== "POST") {
      return reply({ devices: [...devices].map(([key, device]) => publicDevice(key, device)) });
    }
    if (route === "/api/history") return reply({ history });
    if (route === "/api/devices" || route === "/api/device-name") {
      const creating = route === "/api/devices";
      const name = body.name?.trim();
      if (!name || name.length > 32 || (creating && (
        !/^[A-Za-z0-9._-]{1,128}$/.test(body.token) ||
        [...devices.values()].some(device => device.token === body.token)
      ))) return reply({}, 400);
      if (creating) {
        const key = "demo-" + ++sequence;
        const device = { name, token: body.token, paired: false, stage: "locked" };
        devices.set(key, device);
        return reply(publicDevice(key, device), 201);
      }
      if (!row) return reply({}, 404);
      row.name = name;
      return reply(publicDevice(id, row));
    }
    if (!row) return reply({}, 404);

    switch (route) {
      case "/api/status":
        el("apk-version").textContent = row.apk || "—";
        el("poll-period").textContent = row.period ? row.period + " giây" : "Chưa báo cáo";
        el("last-contact").textContent = row.last ? time.format(row.last * 1000) : "Chưa liên lạc";
        return reply({ online: !!row.online, stage: row.stage, state: row.state || "none", offered: row.offered });
      case "/api/device-token":
        return reply({ token: row.token });
      case "/api/device-unpair":
        Object.assign(row, { paired: false, online: false, stage: "locked", state: "none",
          last: null, apk: null, period: null });
        for (const entry of history) {
          if (entry.device === id && entry.state === "pending") entry.state = "unpaired";
        }
        return reply(publicDevice(id, row));
      case "/api/command": {
        const minutes = body.minutes;
        if (!Number.isInteger(minutes) || minutes < 0 || minutes > 1440) return reply({}, 400);
        const state = row.online ? (minutes ? "waiting" : "locked") : "pending";
        if (row.online) Object.assign(row, { last: now(), stage: state, offered: minutes });
        row.state = row.online ? "applied" : "pending";
        history.unshift({ created: now(), device: id, name: row.name, minutes, state });
        return reply({ id: ++sequence });
      }
      default:
        return reply({}, 404);
    }
  };

  const currentVersion = el("server-version");
  const check = el("check-server-update");
  const release = el("release-info");
  const prepare = el("prepare-server-update");
  const confirm = el("confirm-server-update");
  const feedback = el("server-update-status");
  const scenario = el("update-scenario");
  const latest = "2.0.2";
  const wait = ms => new Promise(resolve => setTimeout(resolve, ms));

  check.onclick = () => {
    const available = currentVersion.textContent !== latest;
    release.hidden = !available;
    prepare.hidden = !available;
    confirm.hidden = true;
    feedback.textContent = available ? "Có bản cập nhật " + latest + "." : "Đang dùng bản mới nhất.";
  };
  prepare.onclick = () => {
    prepare.hidden = true;
    confirm.hidden = false;
    el("install-server-update").focus();
  };
  el("cancel-server-update").onclick = () => {
    confirm.hidden = true;
    prepare.hidden = false;
    prepare.focus();
  };
  el("install-server-update").onclick = async () => {
    confirm.hidden = true;
    check.disabled = true;
    scenario.disabled = true;
    feedback.textContent = "Đang tải và xác minh chữ ký gói cập nhật…";
    await wait(700);
    feedback.textContent = "Đang khởi động lại và kiểm tra máy chủ…";
    await wait(900);
    if (scenario.value === "rollback") {
      feedback.textContent = "Kiểm tra thất bại. Máy chủ đã khôi phục phiên bản " + currentVersion.textContent + ".";
      prepare.hidden = false;
    } else {
      currentVersion.textContent = latest;
      release.hidden = true;
      feedback.textContent = "Máy chủ đã cập nhật lên " + latest + ".";
    }
    check.disabled = false;
    scenario.disabled = false;
    check.focus();
  };
})();
