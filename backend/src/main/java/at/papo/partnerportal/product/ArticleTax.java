package at.papo.partnerportal.product;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

// USt rules of the article-tax spec (extend-article-master D1/D2): the net price with four decimals
// is the master value, gross is derived per piece. Legacy order lines without a net snapshot keep
// the old derivation of net from gross. AT and DE rates are fixed sets (no TaxRate entity).
public final class ArticleTax {

    public static final BigDecimal DEFAULT_RATE = BigDecimal.valueOf(20);

    public static final List<BigDecimal> ALLOWED_RATES = List.of(
            BigDecimal.valueOf(20), BigDecimal.valueOf(13), BigDecimal.valueOf(10), BigDecimal.ZERO);

    public static final List<BigDecimal> ALLOWED_RATES_DE = List.of(
            BigDecimal.valueOf(19), BigDecimal.valueOf(7), BigDecimal.ZERO);

    public static final String INVALID_RATE_MESSAGE = "Bitte einen gültigen Steuersatz wählen.";

    public static final int NET_SCALE = 4;

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    // Intermediate scale for unrounded line values; far below a cent, rounded once per total.
    private static final int EXACT_SCALE = 10;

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
        return exactNet(gross, rate).setScale(2, RoundingMode.HALF_UP);
    }

    // Gross unit price derived from the net master value, rounded to cents.
    public static BigDecimal grossFromNet(BigDecimal net, BigDecimal rate) {
        return net.multiply(HUNDRED.add(rate)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    static BigDecimal exactNet(BigDecimal gross, BigDecimal rate) {
        return gross.multiply(HUNDRED).divide(HUNDRED.add(rate), EXACT_SCALE, RoundingMode.HALF_UP);
    }

    // unitNet is null for legacy order lines from before net snapshots existed.
    public record Line(BigDecimal unitGross, int quantity, BigDecimal rate, BigDecimal unitNet) {
        public Line(BigDecimal unitGross, int quantity, BigDecimal rate) {
            this(unitGross, quantity, rate, null);
        }
    }

    // Gross is exact (cents x quantity); net is the sum of net x quantity (legacy lines: derived
    // from gross), rounded once; tax is the difference, so net + tax always equals gross.
    public record Totals(BigDecimal gross, BigDecimal net, BigDecimal tax) {
    }

    public static Totals totals(List<Line> lines) {
        BigDecimal gross = BigDecimal.ZERO.setScale(2);
        BigDecimal exactNet = BigDecimal.ZERO;
        for (Line line : lines) {
            BigDecimal lineGross = line.unitGross().multiply(BigDecimal.valueOf(line.quantity()));
            gross = gross.add(lineGross);
            exactNet = exactNet.add(line.unitNet() == null ? exactNet(lineGross, line.rate())
                    : line.unitNet().multiply(BigDecimal.valueOf(line.quantity())));
        }
        BigDecimal net = exactNet.setScale(2, RoundingMode.HALF_UP);
        return new Totals(gross, net, gross.subtract(net));
    }
}
