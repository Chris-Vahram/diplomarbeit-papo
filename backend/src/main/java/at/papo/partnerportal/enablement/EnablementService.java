package at.papo.partnerportal.enablement;

import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.PartnerService;
import at.papo.partnerportal.product.Product;

import at.papo.partnerportal.security.CurrentCompany;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Set;

@ApplicationScoped
public class EnablementService {

    @Inject
    at.papo.partnerportal.career.CareerService careerService;

    @Inject
    PartnerService partnerService;

    @Inject
    CurrentCompany currentCompany;

    public List<EnablementDto> listForPartner(Long partnerId) {
        Partner partner = findPartnerOrThrow(partnerId);
        at.papo.partnerportal.order.OwnPurchaseService.Rates own = ownPurchaseService.ratesFor(partner);
        Set<Long> enabledProductIds = ProductEnablement.<ProductEnablement>list("partner", partner).stream()
                .map(e -> e.product.id)
                .collect(java.util.stream.Collectors.toSet());
        return Product.<Product>find("select p from Product p left join fetch p.articleCategory left join fetch p.commissionModel"
                        + " where p.company = ?1 order by p.id", partner.company).list().stream()
                .map(product -> {
                    var model = product.commissionModel;
                    return EnablementDto.from(product, enabledProductIds.contains(product.id), own.rateFor(model),
                            own.belowThreshold(model) ? model.ownDiscountThresholdPp.subtract(own.cumulativePp()) : null);
                })
                .toList();
    }

    @Transactional
    public void enable(Long partnerId, Long productId) {
        Partner partner = findPartnerOrThrow(partnerId);
        Product product = findProductOrThrow(productId);
        boolean exists = ProductEnablement.count("partner = ?1 and product = ?2", partner, product) > 0;
        if (!exists) {
            ProductEnablement enablement = new ProductEnablement();
            enablement.partner = partner;
            enablement.product = product;
            enablement.persist();
        }
    }

    @Transactional
    public void disable(Long partnerId, Long productId) {
        Partner partner = findPartnerOrThrow(partnerId);
        Product product = findProductOrThrow(productId);
        ProductEnablement.delete("partner = ?1 and product = ?2", partner, product);
    }

    // Each article carries PP, QP and the rate of the partner's current level for its model (D9).
    @Inject
    at.papo.partnerportal.order.OwnPurchaseService ownPurchaseService;

    public List<PartnerProductDto> listEnabledProducts(Partner partner) {
        java.util.Map<Long, java.math.BigDecimal> rates = careerService.salesPercentByModel(partner.careerLevel);
        at.papo.partnerportal.order.OwnPurchaseService.Rates own = ownPurchaseService.ratesFor(partner);
        return ProductEnablement.<ProductEnablement>find(
                "select e from ProductEnablement e join fetch e.product p left join fetch p.articleCategory "
                        + "left join fetch p.commissionModel where e.partner = ?1 order by p.id", partner).list().stream()
                .map(e -> {
                    var model = e.product.commissionModel;
                    java.math.BigDecimal missing = own.belowThreshold(model)
                            ? model.ownDiscountThresholdPp.subtract(own.cumulativePp()) : null;
                    return PartnerProductDto.from(e.product, model == null ? null : rates.get(model.id),
                            own.rateFor(model), missing);
                })
                .toList();
    }

    public boolean isEnabledForPartner(Partner partner, Long productId) {
        return ProductEnablement.count("partner = ?1 and product.id = ?2", partner, productId) > 0;
    }

    public long countEnabledForPartner(Partner partner) {
        return ProductEnablement.count("partner", partner);
    }

    private Partner findPartnerOrThrow(Long partnerId) {
        return partnerService.findOrThrow(partnerId);
    }

    // Only articles of the caller's company can be enabled (partner and article in one company).
    private Product findProductOrThrow(Long productId) {
        Product product = Product.find("id = ?1 and company = ?2", productId, currentCompany.resolve()).firstResult();
        if (product == null) {
            throw new ApiException(404, "Artikel nicht gefunden.");
        }
        return product;
    }
}
