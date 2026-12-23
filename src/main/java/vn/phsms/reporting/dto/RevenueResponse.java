package vn.phsms.reporting.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * What one Clinic earned through one Payment Method, {@code CASH} or {@code BANK_TRANSFER}, in the day or the month
 * that starts on {@code startsOn}, a local date in Asia/Ho_Chi_Minh. {@code revenue} is in whole VND, and negative when
 * more was refunded than paid.
 */
public record RevenueResponse(
        UUID clinicId, String clinicName, LocalDate startsOn, String paymentMethod, long revenue) {}
