# Customer is identified by phone number; the app account is optional

Many Customers phone the Clinic or walk in and never install the app, so Customer Service Staff create the Customer record from a phone number alone. When that person later signs up in the Flutter app, Firebase Phone Auth verifies the same number by OTP and the new Customer Account attaches to the existing Customer, with all Pets and Visit history. The phone number is therefore the Customer's identity across every Clinic, and changing it is a staff-assisted operation.

## Considered Options

- Email or username signup: rejected because front-desk staff cannot create a usable identity for walk-in Customers without one.
- Vietnamese SMS providers or Zalo ZNS for OTP: rejected for the MVP because of per-message cost and brandname registration; Firebase is free at this scale and integrates directly with Flutter.

## Consequences

- Customer Service Staff at any Clinic change a Customer's phone number, for example when it was mistyped. Only the ids of the Customer and the staff member are recorded, in the log: whoever holds the new number can read the Customer's records, and nothing in the system asks for a proof of it.
- Changing the number closes the Customer Account, because the person signed in with the old number may be somebody else. They lose access at once and get no more notifications. The Customer gets a new Customer Account when they sign in with the new number.
- A Customer whose number was mistyped often signs up in the app first, which creates a second Customer with the right number and no Pets. The first one can still take that number over: a Customer who never had a Pet is deleted, with the name and contact details they gave. This is the only way a Customer is deleted.
- A number of a Customer who has or had a Pet is refused. Merging two Customers with a history is not supported.
