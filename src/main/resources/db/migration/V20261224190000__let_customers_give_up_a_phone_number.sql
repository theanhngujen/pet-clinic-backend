-- Customer Service Staff change a Customer's phone number (ADR 0001). That closes the Customer Account, since nobody
-- verified the new number yet. When the number belongs to a Customer who never had a Pet, that Customer is deleted: no
-- other module refers to them, because every Appointment, Visit and Invoice is for a Pet.
grant delete on customers.customer to phsms_app;
grant delete on customers.customer_account to phsms_app;
