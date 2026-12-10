# FR – Customer Experience (CX)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-CX |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [20 Roadmap](../20-mvp-and-release-roadmap.md), [01 Vision §3.3](../01-project-vision-and-scope.md#33-features-that-look-useful-but-have-doubtful-mvp-value) |

**Prioritisation rationale:**
- Reviews and complaints support trust in discovery, which becomes relevant once public discovery has traction. They are planned for R2.
- Loyalty and tiers add commercial complexity (who funds the points, across which branches), and their value is unproven before the core is adopted.

---

### FR-CX-001 — Rate and review a completed visit
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner (primary)
- **Trigger:** A ServiceOrder is completed.
- **Preconditions:** The reviewer was the customer of that ServiceOrder; within the review window (configurable).
- **Inputs:** Rating (1–5), comment, optional per-service rating.
- **Behavior:** The system shall accept one review per ServiceOrder, mark it as a verified visit, and publish it on the branch profile after automated content checks.
- **Outputs → Post:** Review `PUBLISHED`/`PENDING_MODERATION`.
- **Business Rules:** BR-DAT-002
- **Dependencies:** FR-APT-016
- **AC:**
  - AC1: Given an owner who did not have a completed visit, Then the review is refused.

### FR-CX-002 — Respond to and moderate reviews
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary); Platform Administrator (secondary, moderation)
- **Trigger:** New review or report.
- **Preconditions:** Review exists.
- **Inputs:** Response text; moderation decision with reason.
- **Behavior:** The system shall let the organization publish one public response. Only the platform can hide a review, and only for policy violations; the organization cannot delete reviews. Responses must not disclose clinical details.
- **Outputs → Post:** Response; moderation log.
- **Business Rules:** BR-SEC-007
- **Dependencies:** FR-CX-001
- **AC:**
  - AC1: Given a Branch Manager, When attempting to delete a review, Then the action is unavailable.

### FR-CX-003 — Handle complaints
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner (primary); Branch Manager (secondary)
- **Trigger:** The owner submits a complaint linked to a visit, stay or invoice.
- **Preconditions:** A relation to the organization exists.
- **Inputs:** Category, description, attachments.
- **Behavior:** The system shall create a private ticket (`OPEN`→`IN_PROGRESS`→`RESOLVED`/`CLOSED`) with a response-time target configured by the organization, and keep a communication log.
- **Outputs → Post:** Ticket.
- **Business Rules:** BR-SEC-001
- **Dependencies:** FR-NOT-001
- **AC:**
  - AC1: Given a ticket past its target time, Then it is highlighted to the Branch Manager.

### FR-CX-004 — Favourite branches
- **Priority:** COULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner (primary)
- **Trigger:** The owner marks a branch.
- **Preconditions:** –
- **Inputs:** Branch.
- **Behavior:** The system shall keep a favourites list for quick booking.
- **Outputs → Post:** List.
- **Business Rules:** –
- **Dependencies:** FR-APT-001
- **AC:**
  - AC1: Given a favourite branch that is closed, Then it is shown as closed.

### FR-CX-005 — Loyalty points
- **Priority:** COULD · **Release:** R4 · **Status:** DEFERRED · **Objective:** BO-01
- **Actors:** Pet Owner (primary); Cashier (secondary)
- **Trigger:** An invoice is paid.
- **Preconditions:** The organization enabled a loyalty programme.
- **Inputs:** Earning and redemption rules per organization.
- **Behavior:** The system shall accrue points per organization (not cross-organization), redeem them as a payment method, and reverse points on refund.
- **Outputs → Post:** Points ledger.
- **Business Rules:** BR-FIN-004
- **Dependencies:** FR-PAY-009
- **AC:**
  - AC1: Given a refund of a paid invoice, Then the points earned on it are reversed.

### FR-CX-006 — Membership tiers
- **Priority:** WONT · **Release:** R4 · **Status:** DEFERRED · **Objective:** BO-01
- **Actors:** Organization Owner (primary)
- **Trigger:** –
- **Preconditions:** FR-CX-005.
- **Inputs:** Tier rules.
- **Behavior:** The system shall assign tiers by spend or points with tier benefits. Not specified further until loyalty is validated.
- **Outputs → Post:** –
- **Business Rules:** –
- **Dependencies:** FR-CX-005
- **AC:**
  - AC1: To be defined when the requirement is activated (deliberately deferred; see [20 Roadmap](../20-mvp-and-release-roadmap.md)).
