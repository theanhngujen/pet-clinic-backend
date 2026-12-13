# FR – Notification & Communication (NOT)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-NOT |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [08 External Interfaces](../08-external-interface-requirements.md), [Global Rules](../06-business-rules/global-business-rules.md) |

**Channels (DEC-12):**
- MVP: in-app and email.
- SHOULD in R1: SMS for OTP.
- R2: Zalo notifications (provider terms NEED VALIDATION).
- Realtime chat: optional enhancement, R4.

---

### FR-NOT-001 — Send event notifications
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** System (primary); Email Service, SMS/Zalo Provider (secondary); Pet Owner (recipient)
- **Trigger:** Business events: appointment created, confirmed, rejected, changed, cancelled; hold expiring; pet ready; add-on approval request; results released; quotation sent; payment, refund; boarding update; recall notice.
- **Preconditions:** A template exists for the event.
- **Inputs:** Event, recipient, data.
- **Behavior:** The system shall render the organization's template in the recipient's language and send it through the recipient's preferred channels allowed for the category. It deduplicates on (event ID, recipient, channel).
- **Outputs → Post:** Notification `QUEUED`→`SENT`/`DELIVERED`/`FAILED`.
- **Business Rules:** BR-DAT-007, BR-DAT-010
- **Dependencies:** FR-NOT-003, FR-NOT-004
- **AC:**
  - AC1: Given the same event processed twice, Then the recipient receives one message per channel.
  - AC2: Given a message about clinical results, Then the body contains no diagnostic details and links to the authenticated portal instead.

### FR-NOT-002 — Schedule reminders
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** System Scheduler (primary)
- **Trigger:** Appointment time, vaccination or preventive due date, follow-up recommendation, post-op instruction schedule, boarding check-out.
- **Preconditions:** Reminder offsets configured by the organization.
- **Inputs:** Due items.
- **Behavior:** The system shall create reminder jobs at the configured offsets, cancel them when they become obsolete (booked, satisfied, cancelled, pet deceased or recipient authorization ended on transfer), and send them through FR-NOT-001.
- **Outputs → Post:** Reminders sent once.
- **Business Rules:** BR-MED-007, BR-VAC-007
- **Dependencies:** FR-NOT-001
- **AC:**
  - AC1: Given a vaccination already satisfied, Then its pending reminder is cancelled.

### FR-NOT-003 — Manage templates
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Organization Owner, Branch Manager (primary); Platform Administrator (secondary, defaults)
- **Trigger:** Setup.
- **Preconditions:** –
- **Inputs:** Event, channel, language (vi, en), text with allowed placeholders.
- **Behavior:** The system shall provide platform default templates that organizations can override. It validates placeholders and channel length limits. Provider-pre-approved templates (e.g. Zalo) are flagged as locked.
- **Outputs → Post:** Template version.
- **Business Rules:** –
- **Dependencies:** EXT-04
- **AC:**
  - AC1: Given an unknown placeholder, Then saving is refused.

### FR-NOT-004 — Manage notification preferences and consent
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner, staff (primary)
- **Trigger:** Settings change, or unsubscribe link.
- **Preconditions:** –
- **Inputs:** Channel per category (service-critical / reminders / marketing), quiet hours.
- **Behavior:** The system shall store preferences and keep a separate opt-in for marketing (withdrawable at any time, with a recorded consent version). Service-critical messages (e.g. appointment cancelled by the clinic, recall) are always delivered through at least one channel.
- **Outputs → Post:** Preferences.
- **Business Rules:** BR-DAT-010
- **Dependencies:** –
- **AC:**
  - AC1: Given an owner without marketing opt-in, Then no promotional message is sent.

### FR-NOT-005 — Track delivery and retry
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** System (primary); Branch Manager (secondary)
- **Trigger:** Send result or provider callback.
- **Preconditions:** –
- **Inputs:** Provider status.
- **Behavior:** The system shall record the delivery status, retry transient failures with backoff, fall back to the next channel for service-critical messages, and show failed critical messages to staff for a manual call.
- **Outputs → Post:** Status history.
- **Business Rules:** BR-DAT-007
- **Dependencies:** EXT-02, EXT-03, EXT-04
- **AC:**
  - AC1: Given a critical message that failed on all channels, Then it appears on the branch's "call the owner" list.

### FR-NOT-006 — In-app notification centre
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** All users (primary)
- **Trigger:** A notification is created.
- **Preconditions:** –
- **Inputs:** –
- **Behavior:** The system shall show the user's notifications for the active context (owner or organization context) with read/unread state and deep links that are access-checked.
- **Outputs → Post:** –
- **Business Rules:** BR-SEC-001
- **Dependencies:** FR-AUTH-012
- **AC:**
  - AC1: Given a staff member in Org A context, Then Org B notifications are not listed.

### FR-NOT-007 — Staff operational alerts
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** System (primary); staff by role (recipients)
- **Trigger:** Low stock and expiry; critical lab value; sample rejected; overdue medication task; overdue pick-up; missed recovery check; work needing reassignment; refund awaiting approval.
- **Preconditions:** –
- **Inputs:** Alert rules per type, recipients by role and branch.
- **Behavior:** The system shall raise alerts to the right roles in the branch. Alerts that require acknowledgement stay open until acknowledged, and escalate after a configurable time.
- **Outputs → Post:** Alert lifecycle `OPEN`→`ACKNOWLEDGED`→`RESOLVED`.
- **Business Rules:** BR-LAB-006
- **Dependencies:** FR-NOT-006
- **AC:**
  - AC1: Given a critical lab value not acknowledged within the configured time, Then it escalates to the Branch Manager.
