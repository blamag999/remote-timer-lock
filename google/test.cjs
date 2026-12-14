// Run locally with node. No Google account or network required.
const vm = require("node:vm");
const fs = require("node:fs");
const crypto = require("node:crypto");
const assert = require("node:assert/strict");
const secret = crypto.randomBytes(32).toString("hex");
const mac = (s, k) => crypto.createHmac("sha256", k).update(s).digest();
const rows = [];
let clock = Date.now();
class Clock extends Date {
  constructor(t) { super(t ?? ++clock); }
}
const createSheet = rows => ({
  getLastRow: () => rows.length,
  appendRow: r => rows.push(r),
  getRange: (start, _, n) => ({
    getValues: () => rows.slice(start - 1, start - 1 + n),
    setNumberFormats() { return this; },
    setValues: ([row]) => { rows[start - 1] = row; assert.ok(rows.length <= 101); },
    sort: () => rows.splice(1, n, ...rows.slice(1).sort((a,b) => b[0] - a[0]))
  })
});
const usage = [];
const sheet = createSheet(rows), usageSheet = createSheet(usage);
const context = {
  Date: Clock,
  Utilities: {computeHmacSha256Signature: (s,k) => [...mac(s,k)], Charset: {}},
  PropertiesService: {getScriptProperties: () => ({getProperty: () => secret})},
  LockService: {getScriptLock: () => ({tryLock: () => true, releaseLock() {}})},
  SpreadsheetApp: {openById: () => ({getSheetByName: name => name === "Usage" ? usageSheet : sheet}), flush() {}},
  ContentService: {createTextOutput: s => ({setMimeType: () => JSON.parse(s)}), MimeType: {}}
};
vm.runInNewContext(fs.readFileSync(__dirname + "/Code.gs","utf8"), context);
function send(i, invalid = false, age = 0) {
  const payload = JSON.stringify({sent: Math.floor(Date.now()/1000) - age,
    id: i.toString(16).padStart(32,"0"), device: (i%2).toString().repeat(24),
    code: "network", at: Date.now(), platform: i%2 ? "android" : "windows", version:"1.0", detail:i});
  const signature = invalid ? "" : mac(payload,secret).toString("hex");
  return context.doPost({postData:{contents:JSON.stringify({payload,signature})}});
}
assert.deepEqual(send(1,true),{});
assert.deepEqual(send(1,false,600),{});
for(let i=1;i<=105;i++) assert.ok(send(i).ack);
assert.ok(send(63).ack);
assert.deepEqual(rows.slice(1).map(row => row[6]),Array.from({length:100},(_,i)=>105-i));
console.log("Web App simulation passed");
function usagePost(i, seq, ms) {
  const payload = JSON.stringify({sent:Math.floor(Date.now()/1000), at:1000+i,
    code:"usage", platform:"android", version:"1.0", id:i.toString(16).padStart(32,"0"),
    device:"a".repeat(24), minutes:5, source:"3", seq, apps:[["=example",ms],["B",1000]]});
  const signature = mac(payload,secret).toString("hex");
  return context.doPost({postData:{contents:JSON.stringify({payload,signature})}});
}
for (let i=1;i<=105;i++) assert.ok(usagePost(i,"9",1000).ack);
assert.ok(usagePost(105,"10",7000).ack);
assert.ok(usagePost(105,"10",7000).ack);
assert.ok(usagePost(105,"9",1000).ack);
assert.equal(usage.length,101);
assert.equal(usage[1][6],8000);
assert.equal(usage[100][0].getTime(),1006);
assert.equal(rows[1][6],105);
console.log("Usage retries, ordering and separate retention passed");
