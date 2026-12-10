// Generates docs/design/10-traceability.md from SRS FR files and the SDS endpoint catalogue.
// Usage (from anywhere): node tools/gen-design-trace.js [repoRoot]
const fs = require('fs');
const path = require('path');
const root = process.argv[2] || path.join(__dirname, '..');
const frDir = path.join(root, 'docs/requirements/05-functional-requirements');
const apiDoc = fs.readFileSync(path.join(root, 'docs/design/04-api-design.md'), 'utf8');

const moduleMap = {
  AUTH: 'identity', ORG: 'organization', PET: 'pet', STF: 'staff', RES: 'resource', SVC: 'catalog',
  APT: 'booking', VAC: 'vaccination', MED: 'medical', RX: 'prescription', GRM: 'grooming', HTL: 'boarding',
  LAB: 'laboratory', SUR: 'surgery', INV: 'inventory', PAY: 'billing', NOT: 'notification', CX: 'experience',
  RPT: 'reporting', ADM: 'platform',
};
const special = { 'FR-ADM-003': 'audit', 'FR-PET-013': 'records', 'FR-MED-012': 'records' };
const order = Object.keys(moduleMap);

// FR list
const frs = [];
for (const f of fs.readdirSync(frDir)) {
  if (f === 'README.md') continue;
  const txt = fs.readFileSync(path.join(frDir, f), 'utf8');
  const re = /^### (FR-[A-Z]+-\d{3}) — (.+)\r?\n- \*\*Priority:\*\* (\w+) · \*\*Release:\*\* (R\d)/gm;
  let m;
  while ((m = re.exec(txt))) frs.push({ id: m[1], title: m[2].trim(), pri: m[3], rel: m[4], file: f });
}

// Endpoint catalogue rows: | Method | Path | Purpose | FR |
const map = {};
const unknown = [];
const ids = new Set(frs.map((x) => x.id));
for (const line of apiDoc.split(/\r?\n/)) {
  const cells = line.split('|').map((c) => c.trim());
  if (cells.length < 6) continue;
  const frCell = cells[4];
  const found = frCell.match(/FR-[A-Z]+-\d{3}/g);
  if (!found || !/^(GET|POST|PUT|PATCH|DELETE|–|[A-Z, ]+)$/.test(cells[1])) continue;
  for (const id of found) {
    if (!ids.has(id)) unknown.push(id);
    (map[id] = map[id] || []).push(cells[1] === '–' ? cells[2] : `${cells[1]} ${cells[2]}`);
  }
}

frs.sort((a, b) => {
  const pa = a.id.split('-')[1], pb = b.id.split('-')[1];
  return order.indexOf(pa) - order.indexOf(pb) || a.id.localeCompare(b.id);
});
const missing = frs.filter((x) => !map[x.id]).map((x) => x.id);

const byRel = {};
for (const x of frs) byRel[x.rel] = (byRel[x.rel] || 0) + 1;

let out = `# 10 – Requirements Traceability

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-10 |
| Version | 0.1.0 |
| Status | Draft – **generated**; do not edit §2 by hand |
| Related | [SRS 16 RTM](../requirements/16-traceability-matrix.md), [04 Endpoint catalogue](04-api-design.md#10-endpoint-catalogue), [02 Modules](02-domain-modules.md) |

## 1. Coverage summary

| Check | Result |
|---|---|
| FRs in the SRS | ${frs.length} (R1 ${byRel.R1 || 0}, R2 ${byRel.R2 || 0}, R3 ${byRel.R3 || 0}, R4 ${byRel.R4 || 0}) |
| FRs mapped to a design module and an API entry | ${frs.length - missing.length} |
| FRs without a design mapping | ${missing.length ? missing.join(', ') : 'none'} |
| Unknown FR IDs referenced by the SDS | ${unknown.length ? [...new Set(unknown)].join(', ') : 'none'} |

Regenerate with \`node tools/gen-design-trace.js\` after any change to the SRS FR files or to [04 §10](04-api-design.md#10-endpoint-catalogue). Use cases, scenarios and acceptance criteria trace to these FRs through [SRS 16](../requirements/16-traceability-matrix.md).

## 2. FR → module → API

| FR | Title | Pri | Rel | Module | API / mechanism |
|---|---|---|---|---|---|
`;
for (const x of frs) {
  const mod = special[x.id] || moduleMap[x.id.split('-')[1]];
  const eps = (map[x.id] || ['—']).join('<br/>');
  out += `| ${x.id} | ${x.title} | ${x.pri} | ${x.rel} | \`${mod}\` | ${eps} |\n`;
}

out += `
## 3. Business rules → enforcement

Individual DB-enforced rules are listed in [03 §6](03-data-model.md#6-key-constraints-mapped-to-business-rules). By category:

| Category | Enforced in | Mechanism |
|---|---|---|
| BR-SEC-* | \`identity\` AuthorizationService, filters, RLS | [06 §4–5](06-security.md#4-tenant-isolation) |
| BR-DAT-* | Shared kernel, DB triggers, idempotency store, audit writer | [03 §1](03-data-model.md#1-physical-conventions), [07 §4](07-transactions-concurrency.md#4-idempotency) |
| BR-ORG-* | \`organization\` policies (versioned + snapshot), \`catalog\` offering guard | [05 §2](05-business-logic.md#2-application-service-conventions) |
| BR-SCH-* | \`resource\` CapacityService, \`booking\` guards, jobs J01/J06/J18/J19 | [07 §3](07-transactions-concurrency.md#3-concurrency-control) |
| BR-MED-*, BR-VAC-*, BR-RX-*, BR-LAB-*, BR-SUR-* | Clinical module aggregates and state machines; \`QualifiedStaffQuery\` | [05 §4–5](05-business-logic.md#4-state-machine-implementation) |
| BR-PET-*, BR-GRM-*, BR-HTL-* | \`pet\`, \`grooming\`, \`boarding\` aggregates; DB uniques | [03 §5](03-data-model.md#5-table-specifications-data-dictionary) |
| BR-INV-* | \`inventory\` StockIssuer, ledger constraints | [05 §5.5](05-business-logic.md#55-stock-issue-br-inv-001006-nfr-di-01) |
| BR-FIN-* | \`billing\` aggregates, locks, gateway callback handler | [07 §2–3](07-transactions-concurrency.md#2-transaction-boundaries) |

Each MUST rule gets ≥ 1 test tagged with its ID (NFR-MNT-03).

## 4. Other SRS artefacts

| Artefact | Traced in |
|---|---|
| NFR-* (64) | [09 §1](09-nfr-deployment-ops.md#1-nfr-realisation) |
| SM-01..SM-21 | [05 §4](05-business-logic.md#4-state-machine-implementation) |
| DEC-01..DEC-19 | [11 §5](11-risks-decisions.md#5-compliance-with-srs-decisions) |
| THR-01..THR-15 | [06 §10](06-security.md#10-threat--control-mapping) |
| EXT-01..EXT-10 | [01 §1](01-architecture.md#1-system-context), [04 §9](04-api-design.md#9-webhooks) |
| RSK-* | [11 §1](11-risks-decisions.md#1-technical-risks) |
| OQ-* | [11 §4](11-risks-decisions.md#4-open-design-decisions) |
`;

fs.writeFileSync(path.join(root, 'docs/design/10-traceability.md'), out);
console.log(JSON.stringify({ frs: frs.length, missing, unknown: [...new Set(unknown)], byRel }));
