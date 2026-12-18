# Customer is identified by phone number; the app account is optional

Many Customers phone the Clinic or walk in and never install the app, so Customer Service Staff create the Customer record from a phone number alone. When that person later signs up in the Flutter app, Firebase Phone Auth verifies the same number by OTP and the new Customer Account attaches to the existing Customer, with all Pets and Visit history. The phone number is therefore the Customer's identity across every Clinic, and changing it is a staff-assisted operation.

## Considered Options

- Email or username signup: rejected because front-desk staff cannot create a usable identity for walk-in Customers without one.
- Vietnamese SMS providers or Zalo ZNS for OTP: rejected for the MVP because of per-message cost and brandname registration; Firebase is free at this scale and integrates directly with Flutter.
