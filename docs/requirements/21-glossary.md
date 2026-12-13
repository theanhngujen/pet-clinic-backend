# 21 – Glossary

| Field | Value |
|---|---|
| Document ID | PHSMS-21 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [03 Stakeholders & Actors](03-stakeholders-and-actors.md), [12 Domain Model](12-conceptual-domain-model.md), [13 Data Dictionary](13-data-dictionary.md) |

Terms are listed alphabetically. The Vietnamese term is a suggested UI label and NEED VALIDATION with pilot clinics.

| Term | Vietnamese (suggested) | Definition |
|---|---|---|
| Actor | Tác nhân | A person or external system that interacts with PHSMS ([03](03-stakeholders-and-actors.md)). |
| Addendum | Bổ sung hồ sơ | A correction or addition to a finalized clinical record. It creates a new version and keeps the original (DEC-10). |
| Appointment | Lịch hẹn | A booking intent for one pet at one branch, with one or more AppointmentItems. It becomes a ServiceOrder at check-in. |
| AppointmentItem | Dịch vụ trong lịch hẹn | One requested service within an appointment, with a planned time and duration. |
| Authorized Caregiver | Người chăm sóc được ủy quyền | A person to whom the owner delegates limited rights for a pet (for example, drop-off and pick-up). |
| Base unit | Đơn vị cơ sở | The smallest unit in which an inventory item is counted (for example, tablet or ml). All stock movements are stored in base units. |
| Branch | Chi nhánh | A physical operating location of an organization. |
| Break-glass access | Truy cập khẩn cấp | Time-limited, approved and audited access by platform support to an organization's data. |
| Cancellation rate | Tỷ lệ hủy lịch | Appointments cancelled ÷ appointments created in the period, at the same branch. A late cancellation is one made inside the policy notice period. |
| Capacity | Sức chứa | The number of parallel uses a resource allows at the same time (for example, one exam room = 1; a kennel type = number of kennels). |
| Check-in | Tiếp nhận | Recording the arrival of a pet. It converts an appointment into a ServiceOrder or starts a walk-in. |
| Consent | Đồng ý | A recorded agreement by the owner (sharing, surgery, anaesthesia, emergency care, notifications). It can be withdrawn. |
| Credit note | Hóa đơn điều chỉnh giảm | An adjustment that reduces an issued invoice. Invoices are never edited after issue. |
| Deposit | Tiền đặt cọc | A Payment with purpose DEPOSIT, allocated to an appointment, quotation or invoice (DEC-09). |
| Encounter | Lượt khám | A clinical contact between a vet and a pet, recorded in SOAP form. It is the medical record unit. |
| Customer | Hồ sơ khách hàng | The clinic organization’s file for one customer. It can exist before the person has a platform account. |
| Employee | Nhân viên | A user's membership in one organization, with role assignments and qualifications. |
| EmploymentPeriod | Đợt làm việc | One uninterrupted period of work for an organization. A returning employee begins a new period under the same membership. |
| FEFO | Hết hạn trước xuất trước | First Expired, First Out: the batch with the earliest expiry is suggested first. |
| Grace period | Thời gian ân hạn | Minutes after a planned start in which a late arrival is still accepted without staff confirmation. |
| Hold | Giữ chỗ | A temporary reservation of capacity, with an expiry time, made while the booking is completed or paid. |
| Idempotency | Tính lũy đẳng | Repeating the same request (for example, a payment callback) has the same effect as doing it once. |
| Kennel | Chuồng lưu trú | A boarding unit of a kennel type, with size and features. |
| Lab order | Chỉ định xét nghiệm | A vet's request for one or more laboratory tests for a pet. |
| MedicationDispense | Lần cấp thuốc | One pickup against a prescription, traced by quantities from individual batches. |
| Merchant of record | Bên bán hàng | The legal party that receives the customer's payment. In PHSMS, the organization (DEC-03). |
| MoSCoW | – | Prioritisation: MUST, SHOULD, COULD, WONT (this time). |
| No-show | Không đến | A confirmed appointment where the pet did not arrive by the end of the grace period and the appointment was not cancelled. |
| No-show rate | Tỷ lệ không đến | No-show appointments ÷ confirmed appointments whose start time is in the period, at the same branch. |
| Organization | Tổ chức | The tenant: a legal business that owns one or more branches. |
| Owner-visible | Chủ nuôi xem được | A visibility class for clinical content that the pet owner can see. Staff-only notes are not shown. |
| Pet Owner | Chủ nuôi | The person legally responsible for the pet in the system. |
| Planned dose | Mũi dự kiến | A due vaccination dose in a pet's vaccination plan. |
| Price snapshot | Ảnh chụp giá | A copy of the price and rules at a point in time, stored on a quotation or invoice line so later price changes do not alter it. |
| Quotation | Báo giá | A versioned price offer (often a range) that the owner accepts before treatment or surgery. |
| Reference range | Khoảng tham chiếu | The normal range for a lab parameter, defined by the clinic per species, age band and analyser. |
| Resource | Tài nguyên | A bookable room, equipment item, kennel or table. |
| Role | Vai trò | A named set of permissions assigned to an employee within a scope (organization or branches). |
| Sample | Mẫu bệnh phẩm | A specimen collected for lab testing. One sample can serve several tests. |
| Service group | Nhóm dịch vụ | One of the six offerings: Vaccination, Medical Exam, Spa/Grooming, Pet Hotel/Boarding, Laboratory, Advanced Surgery. |
| ServiceOrder | Phiếu dịch vụ | The container for one visit: the services actually performed for one pet, linked to billing. |
| ServiceOrderItem | Dịch vụ thực hiện | One service performed or planned within a ServiceOrder, with its outcome and charge basis. |
| Session | Phiên đăng nhập | One signed-in device or browser of a user. It acts in one context at a time (as a pet owner, or as an employee of one organization, FR-AUTH-012). It ends on logout, after a period of inactivity, at its maximum age, or when the system detects that its sign-in was copied to another device. |
| SOAP | – | Subjective, Objective, Assessment, Plan: the structure of an encounter note. |
| Surgery case | Ca phẫu thuật | The full lifecycle of one surgical treatment, from request to discharge or transfer. |
| Tenant | Khách thuê nền tảng | The data isolation boundary. In PHSMS, tenant = Organization (DEC-01). |
| User | Người dùng (tài khoản) | One person's platform account: how they prove who they are (password, verified phone or email) and whether they may sign in (pending verification, active, temporarily locked, closed). One person has exactly one User, whatever roles they hold. Avoid: account (as a separate term). |
| TreatmentEpisode | Đợt điều trị | A course of care for one problem across visits. A single encounter may contribute to several episodes. |
| Unverified record | Hồ sơ chưa xác minh | An owner-entered or external record not yet confirmed by a clinic (DEC-15). |
| Walk-in | Khách vãng lai | A visit without a prior appointment. |
