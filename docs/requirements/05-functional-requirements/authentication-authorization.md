# FR – Authentication & Authorization (AUTH)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-AUTH |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [03 Actors](../03-stakeholders-and-actors.md), [Global Rules](../06-business-rules/global-business-rules.md), [17 Security](../17-security-and-privacy.md) |

**Module purpose:** identity, sessions and scoped role-based access control (RBAC). The scope is Organization → Branch, and one User can hold several memberships.

---

### FR-AUTH-001 — Register user account
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Guest (primary); Email Service, SMS/Zalo Provider (secondary)
- **Trigger:** Guest submits the registration form.
- **Preconditions:** The phone number or email is not linked to an active User.
- **Inputs:** Full name, phone number (mandatory), email (optional), password, acceptance of terms and privacy notice (versioned).
- **Behavior:** The system shall create a User in `PENDING_VERIFICATION` state, store the accepted terms/privacy version and timestamp, and start contact verification (FR-AUTH-002).
- **Outputs → Post:** User created; verification sent → User cannot book until verified.
- **Business Rules:** BR-DAT-010, BR-DAT-012
- **Dependencies:** FR-AUTH-002
- **AC:**
  - AC1: Given an unused phone number, When the Guest registers, Then a User in `PENDING_VERIFICATION` exists and a verification code is sent.
  - AC2: Given a phone number already linked to an active User, When the Guest registers, Then registration is refused with a message offering sign-in or recovery, and the response does not reveal whether the number belongs to a staff account.
  - AC3: Given registration, Then the accepted privacy-notice version is recorded.

### FR-AUTH-002 — Verify contact channel
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Registered User (primary); SMS/Zalo Provider, Email Service (secondary)
- **Trigger:** Registration, a change of phone/email, or account claiming (FR-PET-002).
- **Preconditions:** User exists.
- **Inputs:** One-time code (OTP) or email link token.
- **Behavior:** The system shall verify the channel with a single-use code that expires and is limited in attempts and resend frequency (NFR-SEC-06), and then mark the channel verified.
- **Outputs → Post:** Channel verified; User `ACTIVE`.
- **Business Rules:** BR-DAT-012
- **Dependencies:** EXT-03, EXT-02
- **AC:**
  - AC1: Given a valid unexpired code, When submitted, Then the channel is verified and the code cannot be reused.
  - AC2: Given the attempt limit is reached, When another code is submitted, Then it is rejected and a cooldown applies.

### FR-AUTH-003 — Sign in with credentials
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Registered User (primary)
- **Trigger:** User submits credentials.
- **Preconditions:** User `ACTIVE`.
- **Inputs:** Phone/email, password, second factor if enrolled.
- **Behavior:** The system shall authenticate the user, apply progressive lockout after repeated failures, require the second factor for the context specified in FR-AUTH-006, and create a session bound to the device.
- **Outputs → Post:** Session issued; sign-in audited.
- **Business Rules:** BR-SEC-010, BR-DAT-002
- **Dependencies:** FR-AUTH-006
- **AC:**
  - AC1: Given valid credentials, When signing in, Then a session is created and an audit event is written.
  - AC2: Given N consecutive failures (N configurable, PROPOSED 5), When another attempt is made, Then the account is temporarily locked and the owner is notified.
  - AC3: Given invalid credentials, Then the error message does not reveal which field was wrong.

### FR-AUTH-004 — Sign in with OAuth provider
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Guest / Registered User (primary); OAuth Provider (secondary)
- **Trigger:** User selects "Sign in with Google".
- **Preconditions:** OAuth configured (EXT-05).
- **Inputs:** OAuth authorization response.
- **Behavior:** The system shall sign in an existing User linked to the external identity, or create a User and then require phone verification before booking. A social identity is linked to an existing account only after that account's owner has authenticated.
- **Outputs → Post:** Session; linked identity.
- **Business Rules:** BR-DAT-012
- **Dependencies:** FR-AUTH-002
- **AC:**
  - AC1: Given an OAuth email equal to an existing account's email, When signing in for the first time, Then the system does not link automatically and asks the user to authenticate the existing account first.

### FR-AUTH-005 — Recover password
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Registered User (primary); SMS/Zalo Provider, Email Service (secondary)
- **Trigger:** "Forgot password".
- **Preconditions:** A verified channel exists.
- **Inputs:** Phone/email, OTP, new password.
- **Behavior:** The system shall reset the password after verifying the user through a verified channel, revoke all existing sessions, and notify the user.
- **Outputs → Post:** Password changed; sessions revoked.
- **Business Rules:** BR-SEC-006
- **Dependencies:** FR-AUTH-002
- **AC:**
  - AC1: Given a successful reset, Then every previously issued session is invalid.
  - AC2: Given an unknown identifier, Then the response is the same as for a known one (no user enumeration).

### FR-AUTH-006 — Two-factor authentication
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Registered User (primary)
- **Trigger:** User enrols, or a role that requires 2FA is assigned.
- **Preconditions:** User `ACTIVE`.
- **Inputs:** Time-based one-time password (TOTP) enrolment or OTP via verified channel; recovery codes.
- **Behavior:** The system shall support a second factor. It shall require it for Platform Administrator, Platform Support Agent and Organization Owner, and for any role an organization marks as requiring 2FA.
- **Outputs → Post:** 2FA enrolled.
- **Business Rules:** BR-SEC-010
- **Dependencies:** –
- **AC:**
  - AC1: Given a user with role `PLATFORM_ADMIN` and no 2FA, When signing in, Then personal OWNER functions remain available, and privileged functions stay blocked until enrolment and verification are complete.

### FR-AUTH-007 — Manage sessions
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Registered User (primary); Organization Owner (secondary, for staff)
- **Trigger:** User opens security settings; idle timeout.
- **Preconditions:** Authenticated.
- **Inputs:** Session selection.
- **Behavior:** The system shall list active sessions, allow revoking them, and expire sessions after an idle timeout that is configurable per context (staff shorter than owner).
- **Outputs → Post:** Sessions revoked/expired.
- **Business Rules:** BR-SEC-006
- **Dependencies:** –
- **AC:**
  - AC1: Given a revoked session, When it is used, Then the request is rejected with "unauthenticated".

### FR-AUTH-008 — Provide role templates and permission catalogue
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Platform Administrator (primary)
- **Trigger:** Platform setup or release.
- **Preconditions:** –
- **Inputs:** Permission catalogue; role templates as in [03 §6](../03-stakeholders-and-actors.md#6-rolepermission-matrix-role-templates).
- **Behavior:** The system shall maintain a versioned permission catalogue and predefined role templates. Some permissions require a qualification (e.g. `surgery:approve` requires `SURGERY`).
- **Outputs → Post:** Templates available to all organizations.
- **Business Rules:** BR-SEC-003, BR-SEC-004
- **Dependencies:** –
- **AC:**
  - AC1: Given the template `ORG_OWNER`, Then it contains no clinical write permission.

### FR-AUTH-009 — Assign scoped roles to a membership
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Organization Owner (primary); Branch Manager (secondary, branch scope only)
- **Trigger:** Staff onboarding or a change of duties.
- **Preconditions:** Membership exists (FR-STF-001).
- **Inputs:** Role(s), scope (organization or a list of branches), effective dates.
- **Behavior:** The system shall assign one or more roles to a membership with a scope. A Branch Manager can grant only roles at or below their own level, for their own branches.
- **Outputs → Post:** Role assignments active; audited.
- **Business Rules:** BR-SEC-002, BR-SEC-003, BR-SEC-011
- **Dependencies:** FR-STF-001
- **AC:**
  - AC1: Given a Branch Manager of Branch 1, When granting `ORG_OWNER` or any role for Branch 2, Then the operation is denied.
  - AC2: Given a membership with RECEPTIONIST and CASHIER at Branch 1, Then the user can perform the union of both roles in Branch 1 only.

### FR-AUTH-010 — Enforce tenant-, branch- and object-level authorization
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** All authenticated actors (primary)
- **Trigger:** Every read or write request.
- **Preconditions:** –
- **Inputs:** Active context (user, organization, branch), requested resource and action.
- **Behavior:** The system shall check on the server, for every request, the permission, the tenant ownership of the target object, the branch scope, and object-level rules (own pet, sharing consent, assignment). Access is denied by default.
- **Outputs → Post:** Allow/deny; denials audited.
- **Business Rules:** BR-SEC-001, BR-SEC-002, BR-SEC-003, BR-SEC-004, BR-SEC-007, BR-SEC-012
- **Dependencies:** FR-AUTH-009, FR-PET-011
- **AC:**
  - AC1: Given a user of Org A, When requesting a record ID of Org B, Then the response is "not found" and a security event is logged.
  - AC2: Given a Pet Owner, When requesting another owner's pet by ID, Then access is denied.
  - AC3: Given a Groomer, When requesting the SOAP notes of an encounter, Then access is denied. Alerts and allergies remain visible.

### FR-AUTH-011 — Revoke access immediately
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Organization Owner / Branch Manager (primary)
- **Trigger:** Termination, suspension, or role removal.
- **Preconditions:** Membership active.
- **Inputs:** Membership, reason, effective time.
- **Behavior:** The system shall end the role assignments or membership at the effective time and invalidate the user's sessions in that organization context. The user's other contexts (other organizations, own pets) are not affected.
- **Outputs → Post:** Access removed; audit event; trigger for FR-STF-008.
- **Business Rules:** BR-SEC-006
- **Dependencies:** FR-STF-008
- **AC:**
  - AC1: Given revocation at time T, When the user calls any API of that organization after T, Then it is rejected even with a previously valid session.
  - AC2: Given the same user owns pets, Then owner access remains.

### FR-AUTH-012 — Switch active organization/branch context
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Staff member with several memberships (primary)
- **Trigger:** User selects a context.
- **Preconditions:** At least one active membership.
- **Inputs:** Organization and branch.
- **Behavior:** The system shall operate in exactly one organization context at a time, show the active context visibly, and never combine permissions or data across organizations.
- **Outputs → Post:** Context switched; audited.
- **Business Rules:** BR-SEC-001, BR-SEC-003
- **Dependencies:** FR-AUTH-009
- **AC:**
  - AC1: Given a vet in Org A and Org B, When the context is Org A, Then search results never include Org B customers.

### FR-AUTH-013 — Custom organization roles
- **Priority:** COULD · **Release:** R2 · **Status:** CONFIRMED · **Objective:** BO-08
- **Actors:** Organization Owner (primary)
- **Trigger:** Templates do not fit.
- **Preconditions:** FR-AUTH-008.
- **Inputs:** Role name; permissions chosen from the catalogue.
- **Behavior:** The system shall allow organization-defined roles built from catalogue permissions. Permissions that require a qualification remain gated, and clinical write permissions cannot be added to non-clinical roles.
- **Outputs → Post:** Custom role.
- **Business Rules:** BR-SEC-004
- **Dependencies:** FR-AUTH-008
- **AC:**
  - AC1: Given a custom role containing `medical_record:finalize`, When it is assigned to a user without the veterinarian qualification, Then the permission is ineffective and a warning is shown.

## Approved backend decisions

### Q41

**Sign-in methods.** R1 accepts verified phone or email plus password and Google OIDC. Require authentication of an existing account before linking a matching Google email. Passwordless SMS sign-in is R2, passkeys and Apple sign-in are future options, and Facebook has no current priority.

### Q45

**Role catalogue.** R1 uses versioned role templates and multiple grants per employee. R2 adds organization-defined roles composed from platform permissions. Professional qualifications remain mandatory where the action requires them.

### Q46

**Two-factor authentication.** Require 2FA for Platform Admin, Platform Support, Organization Owner and organization-flagged roles. Other owners may opt in. Support TOTP, single-use recovery codes and policy-permitted SMS/email OTP. A user awaiting enrollment may use personal OWNER functions. Gate the privileged context until enrollment and verification.
