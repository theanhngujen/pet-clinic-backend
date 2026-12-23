package vn.phsms.billing.payos;

/** Where the Customer pays a Payment Link: on its checkout page, or by scanning the QR code that holds this text. */
public record CreatedLink(String checkoutUrl, String qrCode) {}
