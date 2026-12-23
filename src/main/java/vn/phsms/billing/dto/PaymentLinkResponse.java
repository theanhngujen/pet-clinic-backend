package vn.phsms.billing.dto;

import vn.phsms.billing.entity.PaymentLink;

/**
 * Where to pay an Invoice by bank transfer: its full amount in whole VND, the text to show as a QR code, and the
 * checkout page of PayOS.
 */
public record PaymentLinkResponse(long amount, String qrCode, String checkoutUrl) {

    public static PaymentLinkResponse of(PaymentLink link) {
        return new PaymentLinkResponse(link.amount(), link.qrCode(), link.checkoutUrl());
    }
}
