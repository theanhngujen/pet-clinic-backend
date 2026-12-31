# Bank transfers go through PayOS only; refunds happen outside the system

The only Payment Methods are cash and bank transfer, and every bank transfer is a PayOS payment that PayOS confirms, whether the Customer scans the QR at the front desk or pays in the app. PayOS confirms it by its webhook; since a webhook can be lost, the API also asks PayOS about open Payment Links, and an answer that the total arrived counts the same. There is no deposit at booking. Refunds are recorded on the Invoice with a reason and method, but the money is returned outside the system rather than through the PayOS API, which keeps the integration to creating, checking and cancelling Payment Links and receiving confirmations.

## Consequences

- An Invoice is settled by exactly one Payment Method; split payments are not supported. When PayOS received another sum than the total, the Invoice stays Unpaid until staff return the money by hand and the Invoice is paid in full.
- A paid Invoice is immutable and a Visit has exactly one Invoice, so the only correction after payment is a Refund of the full amount. A refunded Visit is not invoiced again.
