package at.papo.partnerportal.product;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;

// USt rules of the article-tax spec (extend-article-master D1/D2): the net price with four decimals
// is the article's master value and the gross price per piece is derived from it. Totals are always
// derived from gross (net = gross / (1 + rate), rounded once), so USt is never negative and old and
// new order lines add up the same way. AT and DE rates are fixed sets (no TaxRate entity).
public final class ArticleTax {

    public static final BigDecimal DEFAULT_RATE = BigDecimal.valueOf(20);

    public static final List<BigDecimal> ALLOWED_RATES = List.of(
            BigDecimal.valueOf(20), BigDecimal.valueOf(13), BigDecimal.valueOf(10), BigDecimal.ZERO);

    public static final List<BigDecimal> ALLOWED_RATES_DE = List.of(
            BigDecimal.valueOf(19), BigDecimal.valueOf(7), BigDecimal.ZERO);

    public static final String INVALID_RATE_MESSAGE = "Bitte einen gültigen Steuersatz wählen.";

    public static final int NET_SCALE = 4;

    // Column limits (net numeric(12,4), gross/PP/QP numeric(10,2)); checked before saving so an
    // oversized value is a German validation error instead of a failed flush.
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999.99");
    public static final String TOO_LARGE_MESSAGE = "Wert ist zu groß (höchstens 99.999.999,99).";

    // Checks the value that is actually stored (net rounded to four decimals) and its gross.
    public static boolean fits(BigDecimal net, BigDecimal rate) {
        BigDecimal stored = normalizedNet(net);
        return stored.compareTo(MAX_AMOUNT) <= 0 && grossFromNet(stored, rate).compareTo(MAX_AMOUNT) <= 0;
    }

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private ArticleTax() {
    }

    public static boolean isAllowed(BigDecimal rate) {
        return rate != null && ALLOWED_RATES.stream().anyMatch(allowed -> allowed.compareTo(rate) == 0);
    }

    public static boolean isAllowedDe(BigDecimal rate) {
        return rate != null && ALLOWED_RATES_DE.stream().anyMatch(allowed -> allowed.compareTo(rate) == 0);
    }

    // Stored net price: four decimals, so every two-decimal gross price round-trips exactly.
    public static BigDecimal normalizedNet(BigDecimal net) {
        return net.setScale(NET_SCALE, RoundingMode.HALF_UP);
    }

    // Net master value from a gross price (migration, gross import, reconciliation).
    public static BigDecimal netFromGross(BigDecimal gross, BigDecimal rate) {
        return gross.multiply(HUNDRED).divide(HUNDRED.add(rate), NET_SCALE, RoundingMode.HALF_UP);
    }

    // Stored representation: same scale for equal rates, so 20 and 20.00 compare and print alike.
    public static BigDecimal normalized(BigDecimal rate) {
        return rate.setScale(2, RoundingMode.UNNECESSARY);
    }

    // Net unit price, rounded to cents (display).
    public static BigDecimal net(BigDecimal gross, BigDecimal rate) {
        return gross.multiply(HUNDRED).divide(HUNDRED.add(rate), 2, RoundingMode.HALF_UP);
    }

    // Gross unit price derived from the net master value, rounded to cents.
    public static BigDecimal grossFromNet(BigDecimal net, BigDecimal rate) {
        return net.multiply(HUNDRED.add(rate)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    public record Line(BigDecimal unitGross, int quantity, BigDecimal rate) {
    }

    // Gross is exact (cents x quantity); net is summed from unrounded line values and rounded
    // once; tax is the difference, so net + tax always equals gross (design.md D3).
    public record Totals(BigDecimal gross, BigDecimal net, BigDecimal tax) {
    }

    public static Totals totals(List<Line> lines) {
        BigDecimal gross = BigDecimal.ZERO.setScale(2);
        var grossByRate = new HashMap<BigDecimal, BigDecimal>();
        for (Line line : lines) {
            BigDecimal lineGross = line.unitGross().multiply(BigDecimal.valueOf(line.quantity()));
            gross = gross.add(lineGross);
            grossByRate.merge(line.rate().stripTrailingZeros(), lineGross, BigDecimal::add);
        }
        // Keep a common denominator across the few distinct rates until the final cent rounding.
        BigDecimal numerator = BigDecimal.ZERO;
        BigDecimal denominator = BigDecimal.ONE;
        for (var entry : grossByRate.entrySet()) {
            BigDecimal divisor = HUNDRED.add(entry.getKey());
            numerator = numerator.multiply(divisor).add(entry.getValue().multiply(HUNDRED).multiply(denominator));
            denominator = denominator.multiply(divisor);
        }
        BigDecimal net = numerator.divide(denominator, 2, RoundingMode.HALF_UP);
        return new Totals(gross, net, gross.subtract(net));
    }
}
