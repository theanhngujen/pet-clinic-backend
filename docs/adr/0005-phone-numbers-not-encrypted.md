# Customer phone numbers are stored unencrypted

The repository had been prepared for field-level encryption, but in the MVP Customer phone numbers are stored in plain text and the field-encryption key setting is removed. The phone number is the Customer's identity and lookup key (ADR 0001), so encrypting it would need a deterministic hash column beside it, careful normalisation, and key rotation, all for data that is not specially sensitive. Revisit this if a legal or customer requirement demands encryption at rest, which would then need a data migration.
