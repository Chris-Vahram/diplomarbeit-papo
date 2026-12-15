package at.papo.partnerportal.order;

import at.papo.partnerportal.legal.OrderConfirmation;

import java.time.Instant;

// The confirmation record as the company sees it in the order detail (order-confirmation-with-legal-consent D8).
public record OrderConfirmationDto(
        Instant confirmedAt,
        OrderConfirmation.ActorRole actorRole,
        String login,
        String noticeTextVersion,
        String termsVersion,
        String withdrawalVersion
) {
    public static OrderConfirmationDto from(OrderConfirmation record) {
        if (record == null) {
            return null;
        }
        return new OrderConfirmationDto(record.confirmedAt, record.actorRole,
                record.loginName != null ? record.loginName : record.loginSubject,
                record.noticeTextVersion, record.termsVersion, record.withdrawalVersion);
    }
}
