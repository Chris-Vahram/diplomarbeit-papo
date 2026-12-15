package at.papo.partnerportal.order;

import at.papo.partnerportal.common.AddressRequest;
import at.papo.partnerportal.customer.CustomerType;

// End customer as stored with the order at submission (snapshot-order-addresses D2). Views,
// documents, mails and exports read this, never the live customer. Addresses null = not stored.
public record OrderCustomerDto(
        String displayName,
        String contactLine,
        CustomerType customerType,
        String companyName,
        String salutation,
        String firstName,
        String lastName,
        AddressRequest billingAddress,
        AddressRequest deliveryAddress
) {
    public static OrderCustomerDto from(Order order) {
        return new OrderCustomerDto(order.customerDisplayName(), order.customerContactLine(), order.customerType,
                order.customerCompanyName, order.customerSalutation == null ? null : order.customerSalutation.name(),
                order.customerFirstName, order.customerLastName,
                AddressRequest.from(order.billingAddress), AddressRequest.from(order.shippingAddress));
    }
}
