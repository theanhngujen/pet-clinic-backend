// Generates docs/testing/std/10-traceability.md from the SRS and the STD files.
// Usage (from anywhere): node tools/gen-test-trace.js [repoRoot]
const fs = require("fs"), p = require("path");
const root = process.argv[2] || p.join(__dirname, "..");
const R = p.join(root, "docs/requirements"), T = p.join(root, "docs/testing");
const rd = f => fs.readFileSync(f, "utf8");

// ---- SRS ----
const frDir = p.join(R, "05-functional-requirements");
const frs = {};
for (const f of fs.readdirSync(frDir).filter(f => f !== "README.md")) {
  for (const b of rd(p.join(frDir, f)).split(/^### /m).slice(1)) {
    const m = b.match(/^(FR-([A-Z]+)-\d{3}) — (.*)/); if (!m) continue;
    const pr = b.match(/Priority:\*\* (\w+) · \*\*Release:\*\* (R\d)/);
    const acs = (b.match(/^  - AC\d+:/gm) || []).length;
    frs[m[1]] = { mod: m[2], title: m[3].trim(), pri: pr[1], rel: pr[2], acs };
  }
}
const brs = {};
for (const f of fs.readdirSync(p.join(R, "06-business-rules")).filter(f => f !== "README.md"))
  for (const m of rd(p.join(R, "06-business-rules", f)).matchAll(/^### (BR-([A-Z]+)-\d{3}) — (.*)$/gm)) brs[m[1]] = { cat: m[2], title: m[3].trim() };
const nfrs = {};
for (const m of rd(p.join(R, "07-non-functional-requirements.md")).matchAll(/^\| (NFR-[A-Z]+-\d{2}) \|(.*)$/gm)) {
  const cols = m[2].split("|").map(s => s.trim()); nfrs[m[1]] = { pri: cols[cols.length - 3] || "", st: cols[cols.length - 2] || "" };
}
const sms = [...rd(p.join(R, "11-state-machines.md")).matchAll(/^## (SM-\d{2}) (.*)$/gm)].map(m => [m[1], m[2]]);
const thrs = [...rd(p.join(R, "17-security-and-privacy.md")).matchAll(/^\| (THR-\d{2}) \| ([^|]*)\|/gm)].map(m => [m[1], m[2].trim()]);
const scs = [...rd(p.join(R, "14-business-scenarios.md")).matchAll(/^### (SC-\d{2}) (.*)$/gm)].map(m => [m[1], m[2]]);

// ---- STD ----
const expand = s => {
  const out = [];
  s = s.replace(/\b(FR|BR|NFR)-([A-Z]+)-(\d{2,3})((?:\/\d{2,3})+)/g, (all, k, mod, n, rest) =>
    [n, ...rest.split("/").filter(Boolean)].map(x => `${k}-${mod}-${x}`).join(", "));
  s = s.replace(/\b(FR|BR|NFR)-([A-Z]+)-(\d{2,3})\.\.(?:(?:FR|BR|NFR)-[A-Z]+-)?(\d{2,3})/g, (all, k, mod, a, b) => {
    const w = a.length, r = []; for (let i = +a; i <= +b; i++) r.push(`${k}-${mod}-${String(i).padStart(w, "0")}`); return r.join(", ");
  });
  s = s.replace(/\bSM-(\d{2})\.\.(\d{2})/g, (all, a, b) => { const r = []; for (let i = +a; i <= +b; i++) r.push("SM-" + String(i).padStart(2, "0")); return r.join(", "); });
  s = s.replace(/\bTS-(\d{2})\.\.TS-(\d{2})/g, (all, a, b) => { const r = []; for (let i = +a; i <= +b; i++) r.push("TS-" + String(i).padStart(2, "0")); return r.join(", "); });
  for (const m of s.matchAll(/\b(?:FR|BR|NFR)-[A-Z]+-\d{2,3}\b|\bSM-\d{2}\b|\bSC-\d{2}\b|\bTS-\d{2}\b|\bTHR-\d{2}\b|\bJ\d{2}\b/g)) out.push(m[0]);
  return out;
};
const tcs = []; // {id, reqs, pri, file}
const stdDir = p.join(T, "std");
for (const f of fs.readdirSync(stdDir).filter(f => /^0\d-.*\.md$/.test(f))) {
  for (const line of rd(p.join(stdDir, f)).split("\n")) {
    const m = line.match(/^\| ((?:TC-[A-Z0-9]+|E2E-[A-Z0-9]+)-\d{2,3}) \| ([^|]*) \| (P\d) \|/);
    if (m) tcs.push({ id: m[1], reqs: expand(m[2]), pri: m[3], file: f });
  }
}
// Suite headings (TS-xx) in security file → tests under them
{
  let suite = null;
  for (const line of rd(p.join(stdDir, "05-security.md")).split("\n")) {
    const h = line.match(/^## \d\. (TS-\d{2})/); if (h) suite = h[1]; else if (/^## /.test(line)) suite = null;
    const m = line.match(/^\| (TC-SEC-\d{3}) \|/); if (m && suite) tcs.find(t => t.id === m[1]).reqs.push(suite);
  }
  for (const t of tcs.filter(t => t.file.startsWith("06-"))) t.reqs.push("TS-04");
}
const ids = new Set(), dup = [];
for (const t of tcs) { if (ids.has(t.id)) dup.push(t.id); ids.add(t.id); }
const by = {}; for (const t of tcs) for (const r of new Set(t.reqs)) (by[r] = by[r] || []).push(t.id);
const known = new Set([...Object.keys(frs), ...Object.keys(brs), ...Object.keys(nfrs), ...sms.map(s => s[0]), ...scs.map(s => s[0]), ...thrs.map(t => t[0]), "TS-01", "TS-02", "TS-03", "TS-04", "TS-05"]);
const unknown = [...new Set(tcs.flatMap(t => t.reqs))].filter(r => !known.has(r) && !/^J\d{2}$/.test(r));

// ---- policy ----
const lateCats = new Set(["LAB", "SUR", "GRM", "HTL"]);
const r1Mods = new Set(["APT", "AUTH", "MED", "VAC", "RX", "INV", "PAY"]);
const frPri = f => f.rel !== "R1" ? "–" : f.pri !== "MUST" ? "P3" : r1Mods.has(f.mod) ? "P1" : "P2";
const brRel = (id, b) => lateCats.has(b.cat) ? "R2/R3" : ["BR-FIN-013", "BR-PET-005"].includes(id) ? "R2" : "R1";
const nfrOwner = {
  "NFR-USA-01": "Frontend (usability test)", "NFR-USA-02": "Frontend (UI strings); backend: TC-API-018", "NFR-USA-03": "Frontend", "NFR-USA-04": "Frontend; backend: TC-API-010",
  "NFR-ACC-01": "Frontend", "NFR-PRV-01": "Review: personal-data inventory (SDS 03 §7) at release", "NFR-PRV-02": "AT of FR-NOT-004 / FR-ADM-008 + TC-BR-126",
  "NFR-PRV-03": "Process test, deadline NEED VALIDATION (B-05)", "NFR-PRV-04": "Review: no cross-tenant analytics; TC-SEC-003", "NFR-AUD-02": "Policy, NEED VALIDATION (OQ-10)",
  "NFR-SCAL-03": "Review (files in object storage)", "NFR-MNT-02": "Review", "NFR-INT-03": "COULD, not tested", "NFR-DR-02": "R2", "NFR-LOC-03": "Reference data source NEED VALIDATION (OQ-11)",
  "NFR-LOC-01": "TC-API-018; UI in frontend", "NFR-LOC-02": "TC-API-017; display in frontend",
};

// ---- output ----
const L = [];
const link = { "01-business-rules.md": 1 };
const fmt = a => a && a.length ? [...new Set(a)].join(", ") : "–";
const r1 = Object.entries(frs).filter(([, f]) => f.rel === "R1");
const acR1 = r1.reduce((s, [, f]) => s + f.acs, 0), acAll = Object.values(frs).reduce((s, f) => s + f.acs, 0);
const brR1 = Object.entries(brs).filter(([id, b]) => brRel(id, b) === "R1");
const brR1Cov = brR1.filter(([id]) => by[id]);
const smR1 = ["SM-01", "SM-02", "SM-03", "SM-04", "SM-05", "SM-06", "SM-07", "SM-14", "SM-17", "SM-18", "SM-19", "SM-20"];
const nfrCov = Object.keys(nfrs).filter(n => by[n]);
const nfrOther = Object.keys(nfrs).filter(n => !by[n] && nfrOwner[n]);
const nfrGap = Object.keys(nfrs).filter(n => !by[n] && !nfrOwner[n]);
const relSc = ["SC-01", "SC-02", "SC-03", "SC-04", "SC-21", "SC-22", "SC-24", "SC-25", "SC-26", "SC-27", "SC-28", "SC-30", "SC-31", "SC-32", "SC-33", "SC-34", "SC-35", "SC-37"];
const prCount = {}; for (const t of tcs) prCount[t.pri] = (prCount[t.pri] || 0) + 1;
const fileCount = {}; for (const t of tcs) fileCount[t.file] = (fileCount[t.file] || 0) + 1;

L.push("# STD 10 – Test Traceability and Coverage", "",
  `Generated on ${new Date().toISOString().slice(0, 10)} by \`node tools/gen-test-trace.js\` from the SRS ([RTM](../../requirements/16-traceability-matrix.md), FR, BR, NFR, SM and scenario files) and the STD files. Do not edit by hand; regenerate after any change.`, "",
  "## 1. Coverage summary", "", "| Measure | Value |", "|---|---|",
  `| Explicit test cases (TC/E2E) | ${tcs.length} (P1 ${prCount.P1 || 0}, P2 ${prCount.P2 || 0}, P3 ${prCount.P3 || 0}) |`,
  `| By file | ${Object.entries(fileCount).map(([f, n]) => `${f.slice(0, 2)}: ${n}`).join(", ")} |`,
  `| AC-derived acceptance tests (AT) | ${acAll} for ${Object.keys(frs).length} FRs; R1: ${acR1} ATs for ${r1.length} FRs (scheduled); R2+: ${acAll - acR1} (listed, not scheduled) |`,
  `| R1 FRs with ≥ 1 test | ${r1.length} / ${r1.length} (every FR has ≥ 1 AC); with an explicit TC as well: ${r1.filter(([id]) => by[id]).length} |`,
  `| R1 business rules with ≥ 1 explicit TC | ${brR1Cov.length} / ${brR1.length} |`,
  `| R2/R3 business rules | ${Object.keys(brs).length - brR1.length}: AT only (STP G-01) |`,
  `| R1 state machines with TCs | ${smR1.filter(s => by[s]).length} / ${smR1.length} |`,
  `| NFRs with an explicit TC | ${nfrCov.length} / ${Object.keys(nfrs).length}; other owner or method: ${nfrOther.length}; uncovered: ${nfrGap.length} |`,
  `| AC-REL-02 scenarios with an E2E test | ${relSc.filter(s => by[s]).length} / ${relSc.length} |`,
  `| Security suites TS-01..05 | ${["TS-01", "TS-02", "TS-03", "TS-04", "TS-05"].filter(s => by[s]).length} / 5 |`,
  `| SRS threats (THR) with a test | ${thrs.filter(t => by[t[0]]).length} / ${thrs.length} |`,
  `| Duplicate test IDs / unknown requirement IDs in STD | ${dup.length} / ${unknown.length}${unknown.length ? " (" + unknown.join(", ") + ")" : ""} |`, "");

L.push("## 2. Business rules", "", "| BR | Title | Release | Tests |", "|---|---|---|---|");
for (const [id, b] of Object.entries(brs)) L.push(`| ${id} | ${b.title} | ${brRel(id, b)} | ${by[id] ? fmt(by[id]) : brRel(id, b) === "R1" ? "**GAP**" : "AT only (G-01)"} |`);
L.push("", "## 3. State machines", "", "| SM | Name | Tests |", "|---|---|---|");
for (const [id, n] of sms) L.push(`| ${id} | ${n} | ${by[id] ? fmt(by[id]) : smR1.includes(id) ? "**GAP**" : "AT only (R2/R3)"} |`);
L.push("", "## 4. Non-functional requirements", "", "| NFR | Priority | Status | Tests / method |", "|---|---|---|---|");
for (const [id, n] of Object.entries(nfrs)) L.push(`| ${id} | ${n.pri} | ${n.st} | ${by[id] ? fmt(by[id]) + (nfrOwner[id] ? "; " + nfrOwner[id] : "") : nfrOwner[id] || "**GAP**"} |`);
L.push("", "## 5. Scenarios", "", "| SC | Title | R1 gate (AC-REL-02) | Tests |", "|---|---|---|---|");
for (const [id, n] of scs) L.push(`| ${id} | ${n} | ${relSc.includes(id) ? "Yes" : "No"} | ${by[id] ? fmt(by[id]) : relSc.includes(id) ? "**GAP**" : "Later release"} |`);
L.push("", "## 6. Security suites", "", "| Suite | Tests |", "|---|---|");
for (const s of ["TS-01", "TS-02", "TS-03", "TS-04", "TS-05"]) L.push(`| ${s} | ${fmt(by[s])} |`);
L.push("", "## 6a. Threats (SRS 17)", "", "| THR | Threat | Tests |", "|---|---|---|");
for (const [id, n] of thrs) L.push(`| ${id} | ${n} | ${by[id] ? fmt(by[id]) : "**GAP**"} |`);
L.push("", "## 7. Functional requirements", "",
  "`AT` = acceptance tests `AT-<FR>.AC1..ACn` from the SRS ACs. Test priority per [STD §3](../STD.md#3-acceptance-tests-derived-from-the-rtm).", "",
  "| FR | Title | SRS priority | Release | AT | Test priority | Explicit tests |", "|---|---|---|---|---|---|---|");
for (const [id, f] of Object.entries(frs).sort()) L.push(`| ${id} | ${f.title} | ${f.pri} | ${f.rel} | ${f.acs === 1 ? `AT-${id}.AC1` : `AT-${id}.AC1..AC${f.acs}`} | ${frPri(f)} | ${fmt(by[id])} |`);
const gaps = [
  ...brR1.filter(([id]) => !by[id]).map(([id]) => id), ...smR1.filter(s => !by[s]), ...nfrGap, ...relSc.filter(s => !by[s]), ...thrs.filter(t => !by[t[0]]).map(t => t[0]),
];
L.push("", "## 8. Gaps found by the generator", "", gaps.length ? gaps.map(g => `- ${g}`).join("\n") : "None. R2/R3 rules, machines and scenarios are deferred by design (STP G-01).", "");
fs.writeFileSync(p.join(stdDir, "10-traceability.md"), L.join("\n"));
console.log(JSON.stringify({ tcs: tcs.length, prCount, dup, unknown, brR1: brR1.length, brR1Cov: brR1Cov.length, nfrGap, gaps }, null, 0));
