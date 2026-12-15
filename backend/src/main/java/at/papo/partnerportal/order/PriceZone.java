package at.papo.partnerportal.order;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.Kunde;

// Price zone of an order (snapshot-order-addresses D3). Portal orders follow the delivery country
// (working assumption, open company question in A-04); shop orders always use AT.
public enum PriceZone {
    AT, DE;

    public static PriceZone forPortal(Kunde kunde) {
        Address delivery = kunde.effectiveDeliveryAddress();
        return delivery != null && "DE".equals(delivery.country) ? DE : AT;
    }
}
