# Pet Health System

Management system for a single chain of veterinary clinics serving dogs and cats only: vaccination, medical treatment, surgery, pet export services, and grooming.

## Clinic chain

**Clinic**:
One physical location of the chain where pets are examined and served. The chain itself is not a concept, because there is only one.
_Avoid_: Branch, organization, location

**Opening Hours**:
The hours a Clinic accepts Appointments on each day of the week.
_Avoid_: Schedule, working hours

**Closure Day**:
A date on which a Clinic accepts no Appointments, such as a public holiday.
_Avoid_: Holiday, day off

## People

**Customer**:
The owner of one or more Pets, identified by phone number and shared across all Clinics. A Customer can exist without a Customer Account.
_Avoid_: Owner, client, user

**Customer Account**:
A Customer's login to the mobile app, linked to the Customer through a verified phone number. It is closed when Customer Service Staff change that number; the Customer gets another one when they sign in with the new number.
_Avoid_: User, profile

**Admin**:
Staff who manage chain-wide configuration: services, prices, staff, and Clinics. Belongs to no Clinic.
_Avoid_: Manager, superuser

**Veterinarian**:
Staff allowed to examine, diagnose, prescribe, vaccinate, and operate. Belongs to exactly one Clinic.
_Avoid_: Doctor, vet staff

**Customer Service Staff**:
Staff who handle Customers at the front desk (Appointments, check-in, payment) and who perform grooming Services. Belongs to exactly one Clinic.
_Avoid_: Receptionist, groomer, CS

**Sign-In**:
One person being signed in to one of the apps on one device. It ends when they sign out, when it is revoked, or after 30 days without use.
_Avoid_: Session, login

## Pets

**Pet**:
A dog or a cat that belongs to exactly one Customer. No other species are served. A Pet that has died or that its Customer no longer owns stays on record for its history but is no longer active: it cannot be booked and gets no reminders.
_Avoid_: Animal, patient

## Appointments and visits

**Time Slot**:
A 30-minute period within a Clinic's Opening Hours; the unit of booking.
_Avoid_: Shift, period

**Slot Capacity**:
The maximum number of Appointments of one Service Category that a Clinic accepts in one Time Slot.
_Avoid_: Quota, limit

**Appointment**:
A promise to bring a Pet to a Clinic in a Time Slot for a Service Category. Its states are Booked, CheckedIn, Completed, Cancelled, and NoShow.
_Avoid_: Booking, reservation

**No-Show**:
An Appointment still Booked 30 minutes after its Time Slot started.
_Avoid_: Missed appointment, absence

**Visit**:
One occasion on which a Pet is actually present at a Clinic, overnight stays included. It starts at Appointment check-in, or directly for a walk-in or an Emergency Visit. Its states are Open and Completed.
_Avoid_: Encounter, session, consultation

**Emergency Visit**:
A Visit created by Customer Service Staff at any time, including outside Opening Hours, that uses no Slot Capacity.
_Avoid_: Urgent appointment, walk-in

## Services and pricing

**Service Category**:
A broad group picked when booking, such as medical treatment, vaccination, or grooming. An Admin may leave the booking of one to staff only, as for surgery.
_Avoid_: Department, service type

**Service**:
A specific priced item in the chain-wide price list, belonging to one Service Category.
_Avoid_: Product, item

**Weight Tier**:
A range of Pet weight that sets the price of a grooming Service.
_Avoid_: Size, size class

**Service Performed**:
A Service done for a Pet at a Visit, at the price it had then, or at a price a Veterinarian set with a reason. The Invoice charges it.
_Avoid_: Line item, charge

## Treatment

**Medical Record**:
The clinical record of a Visit: weight, symptoms, diagnosis, treatment plan, and Prescription. It cannot be changed once the Visit is completed.
_Avoid_: Chart, case file

**Addendum**:
A timestamped note a Veterinarian adds to a locked Medical Record; the only way to correct one, or a Surgery of its Visit.
_Avoid_: Edit, correction

**Internal Note**:
The part of a Medical Record that only staff can see.
_Avoid_: Private note, remark

**Medicine**:
An item in the priced medicine catalog, dispensed to a Pet at a Clinic.
_Avoid_: Drug, product

**Prescription**:
The list of Medicines and dosages a Veterinarian prescribes in a Visit.
_Avoid_: Order, script

**Vaccine**:
A vaccine type in the catalog, for one species, with a default interval to the next dose and the Service its Vaccinations are billed as.
_Avoid_: Shot type

**Vaccination**:
The administration of one Vaccine to one Pet during a Visit, with its Next Due Date.
_Avoid_: Injection, shot

**Next Due Date**:
The date a Pet needs its next dose, confirmed by a Veterinarian and defaulted from the Vaccine. It is superseded, no longer due, once a later Vaccination of the same Vaccine is recorded for the Pet.
_Avoid_: Reminder date

**Vaccination Record**:
All Vaccinations of one Pet over time.
_Avoid_: Vaccine history, vaccine book

## Payment

**Invoice**:
A request for payment covering every Service and Medicine of exactly one Visit, settled with exactly one Payment Method. It is issued when the Visit is completed. Its states are Unpaid, Paid, and Refunded. It cannot be changed once paid.
_Avoid_: Bill, receipt, order

**Payment Method**:
Either cash or bank transfer; bank transfers always go through PayOS.
_Avoid_: Card payment, e-wallet

**Payment Link**:
A request at PayOS to transfer the full amount of one Unpaid Invoice, shown as a QR code or a checkout page. An Invoice has at most one open Payment Link; editing or paying it cancels the link.
_Avoid_: Checkout link, transfer request

**Manual Discount**:
A reduction on an Invoice entered by Customer Service Staff, always with a reason. There are no automatic promotions.
_Avoid_: Promotion, voucher, coupon

**Refund**:
The record that money for a paid Invoice was returned, with a reason and the method used. The money itself moves outside the system.
_Avoid_: Cancellation, void

**Revenue**:
The money a Clinic received for Invoices, counted on the day each was paid, less its Refunds, counted on the day each was recorded. A Refund comes off the Payment Method its Invoice was paid with, whatever method returned the money.
_Avoid_: Income, turnover, sales

## Export and surgery (phase 2)

**Microchip**:
A permanent 15-digit ISO identifier that a Pet carries, implanted through a Service in a Visit, or implanted elsewhere and read by staff. A Pet has at most one, and no two active Pets share one.
_Avoid_: Chip ID, tag

**Health Certificate**:
A document with an expiry date, issued by a Veterinarian in a Visit, stating that the Pet was examined and is healthy enough for export. It is not the official export certificate, which only the state veterinary authority issues. It never changes once issued: a wrong one is revoked with a reason.
_Avoid_: Health paper, export paper, quarantine certificate

**Anesthesia Consent**:
A Customer's acceptance, signed on paper, of the risk of anesthesia before a Service that requires it, surgical or not. One covers a whole Visit. Only a Veterinarian may go on without one, with a reason.
_Avoid_: Waiver, agreement

**Surgery**:
The record of one operation on a Pet during a Visit: who operated and when, the anesthetic, what was done, and the aftercare for the Customer to follow at home. The Veterinarian who starts it is its surgeon.
_Avoid_: Surgical operation, surgical procedure
