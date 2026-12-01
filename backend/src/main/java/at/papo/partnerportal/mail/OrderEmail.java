package at.papo.partnerportal.mail;

import at.papo.partnerportal.order.Order;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// Transactional outbox row (send-order-emails design): written in the same transaction as the
// order change, sent later by OrderEmailSender. The unique key prevents duplicate mails per
// order, type and recipient role.
@Entity
@Table(name = "order_email", uniqueConstraints = @UniqueConstraint(columnNames = {"order_id", "type", "recipientRole"}))
public class OrderEmail extends OutboxEmail {

    public enum Type { ORDER_CONFIRMATION, ORDER_NOTICE_PARTNER, ORDER_NOTICE_COMPANY, SHIPPING_CONFIRMATION }

    public enum RecipientRole { CUSTOMER, PARTNER, COMPANY }

    @ManyToOne(optional = false)
    public Order order;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Type type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public RecipientRole recipientRole;

    @Override
    public String typeName() {
        return type.name();
    }
}
