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
  getLastColumn: () => rows[0].length,
  getMaxRows: () => 1000,
  insertRowsAfter() {},
  getLastRow: () => rows.length,
  appendRow: r => rows.push(r),
  getRange: (start, col, n) => ({
    createTextFinder: id => ({matchEntireCell() { return this; },findAll: () =>
      rows.flatMap((row,i)=>row[col-1]===id?[{getRow:()=>i+1}]:[])}),
    getValues: () => rows.slice(start - 1, start - 1 + n),
    setNumberFormats() { return this; },
    setValues: ([row]) => { rows[start - 1] = row; if (rows === sheetRows) assert.ok(rows.length <= 101); },
    sort: () => rows.splice(1, n, ...rows.slice(1).sort((a,b) => b[0] - a[0]))
  })
});
const sheetRows = rows, usage = [], devices = [];
const deviceSheet = createSheet(devices);
const sheet = createSheet(rows), usageSheet = createSheet(usage);
let configuredSecret = secret;
const context = {
  Date: Clock,
  Utilities: {computeHmacSha256Signature: (s,k) => [...mac(s,k)], Charset: {}},
  PropertiesService: {getScriptProperties: () => ({getProperty: key => key==="ERROR_SECRET" ? configuredSecret : "test"})},
  LockService: {getScriptLock: () => ({tryLock: () => true, releaseLock() {}})},
  SpreadsheetApp: {openById: () => ({getSheetByName: name => name === "Devices" ? deviceSheet : name === "Usage" ? usageSheet : sheet}), flush() {}},
  ContentService: {createTextOutput: s => ({setMimeType: () => JSON.parse(s)}), MimeType: {}}
};
vm.runInNewContext(fs.readFileSync(__dirname + "/Code.gs","utf8"), context);
function send(i, invalid = false, age = 0) {
  const payload = JSON.stringify({sent: Math.floor(Date.now()/1000) - age,
    id: i.toString(16).padStart(32,"0"), device: (i%2).toString().repeat(24),
    code: "overlay_attach", at: 1000+i*1800000, platform: i%2 ? "android" : "windows", version:"1.0", detail:i});
  const signature = invalid ? "" : mac(payload,secret).toString("hex");
  return context.doPost({postData:{contents:JSON.stringify({payload,signature})}});
}
assert.deepEqual(send(1,true),{});
assert.deepEqual(send(1,false,600),{});
for(let i=1;i<=105;i++) assert.ok(send(i).ack);
assert.ok(send(63).ack);
assert.deepEqual(rows.slice(1).map(row => row[6]),Array.from({length:100},(_,i)=>105-i));
console.log("Web App simulation passed");
function usagePost(i, seq, ms, at = 1000+i) {
  const payload = JSON.stringify({sent:Math.floor(Date.now()/1000), at,
    name:i===1?"=unsafe":"Poco X3", code:"usage", platform:"android", version:"1.0", id:i.toString(16).padStart(32,"0"),
    device:"a".repeat(24), minutes:5, source:"3", seq, apps:[["=example",ms],["B",1000]]});
  const signature = configuredSecret ? mac(payload,secret).toString("hex") : undefined;
  return context.doPost({postData:{contents:JSON.stringify({payload,signature})}});
}
for (let i=1;i<=105;i++) assert.ok(usagePost(i,"9",1000).ack);
assert.ok(usagePost(105,"10",7000).ack);
assert.ok(usagePost(105,"10",7000).ack);
assert.ok(usagePost(105,"9",1000).ack);
assert.equal(usage[1][11],"'=unsafe");
assert.equal(usage[105][11],"Poco X3");
assert.equal(usage.length,106);
assert.equal(usage[105][6],8000);
assert.equal(usage[1][0].getTime(),1001);
assert.equal(rows[1][6],105);
console.log("Usage retries, ordering and separate retention passed");
const midnight = Date.parse("2026-12-31T17:00:00Z");
assert.ok(usagePost(106,"1",9000,midnight-1).ack);
usage[106].length=10; // legacy ten-column run
assert.ok(usagePost(106,"2",14000,midnight).ack);
assert.ok(usagePost(106,"2",14000,midnight).ack);
assert.deepEqual(JSON.parse(usage[106][10]),{
  "2026-12-31":[["=example",9000],["B",1000]],"2027-01-01":[["=example",5000]]
});
assert.equal(usage.length,107);
console.log("Legacy and midnight usage checks passed");

function unsigned(code, id="b".repeat(32)) {
  const payload = JSON.stringify({sent:Math.floor(Date.now()/1000), id,
    device:"a".repeat(24), code, at:Date.now(), platform:"android", version:"2.2.4",detail:0});
  return context.doPost({postData:{contents:JSON.stringify({payload})}});
}
assert.deepEqual(unsigned("network"),{});
configuredSecret = null;
assert.deepEqual(unsigned("unknown"),{});
assert.deepEqual(unsigned("network"),{ack:"b".repeat(32)});
assert.equal(rows[1][6],105);
assert.ok(unsigned("overlay_attach").ack);
assert.ok(unsigned("overlay_attach","c".repeat(32)).ack);
assert.ok(unsigned("overlay_attach").ack);
assert.equal(rows[1][9],2);
assert.ok(usagePost(107,"1",9000).ack);
assert.equal(rows.length,101);
assert.equal(usage.length,108);
assert.ok(usagePost(108,"1",301000).ack);
assert.equal(rows[1][5],"usage_overrun");
assert.ok(usagePost(108,"1",301000).ack);
assert.equal(rows[1][9],1);
configuredSecret = "short";
assert.deepEqual(unsigned("network"),{});
console.log("Unsigned errors and usage, signed compatibility and validation passed");

configuredSecret=null;
function sync(data) {
  const payload=JSON.stringify({sent:Math.floor(Date.now()/1000),id:"f".repeat(32),
    device:"a".repeat(24),code:"sync",detail:0,at:3000,seen:2500,name:"Tablet A",
    platform:"windows",version:"1.1.0",history:[],...data});
  return context.doPost({postData:{contents:JSON.stringify({payload})}});
}
assert.ok(sync({}).ack);
assert.ok(sync({name:"Tablet B",at:4000,seen:0,platform:"unknown",version:"unknown"}).ack);
assert.ok(sync({}).ack);
assert.equal(devices.length,2);
assert.equal(devices[1][1],"Tablet B");
assert.equal(devices[1][2],"windows");
assert.equal(devices[1][4].getTime(),2500);
const old={id:"e".repeat(32),at:1000,seq:"9",minutes:5,source:"12",apps:[["Video",9000]]};
const before=usage.length;
assert.ok(sync({history:[old]}).ack);
assert.ok(sync({history:[old]}).ack);
assert.equal(usage.length,before+1);
assert.equal(usage[before][0].getTime(),1000);
assert.ok(sync({history:[{...old,seq:"10",minutes:0,apps:[["Video",13000]]}]}).ack);
assert.ok(sync({history:[old]}).ack);
assert.equal(usage[before][6],13000);
assert.equal(usage[before][9],5);
assert.equal(JSON.parse(usage[before][10])["1970-01-01"][0][1],13000);
assert.ok(sync({device:"b".repeat(24),history:[old]}).ack);
assert.equal(usage.length,before+2);
assert.deepEqual(sync({history:Array(6).fill(old)}),{});
console.log("Device rename, offline replay, grant retention and per-device deduplication passed");
