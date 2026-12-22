package erp.invoicing.domain;

import erp.shared.domain.Money;
import erp.shared.domain.TaxDecision;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The sums of an invoice, also for each VAT rate, from the highest one. The VAT in PLN is null when
 * the lines have none.
 */
public record InvoiceTotals(Money net, Money vat, Money gross, Money vatInPln, List<OfRate> rates) {

    /** Lines with the same rate for another reason are apart. */
    public record OfRate(TaxDecision tax, Money net, Money vat, Money gross, Money vatInPln) {}

    private static final Comparator<OfRate> FROM_THE_HIGHEST =
            Comparator.comparing((OfRate sum) -> sum.tax().rate())
                    .reversed()
                    .thenComparing(sum -> sum.tax().country().value())
                    .thenComparing(sum -> sum.tax().basis());

    public InvoiceTotals {
        rates = List.copyOf(rates);
    }

    public static InvoiceTotals of(List<InvoiceLine> lines) {
        var rates =
                lines.stream().collect(Collectors.groupingBy(InvoiceLine::tax)).entrySet().stream()
                        .map(rate ->
                                new OfRate(
                                        rate.getKey(),
                                        sum(rate.getValue(), line -> line.item().net()),
                                        sum(rate.getValue(), InvoiceLine::vat),
                                        sum(rate.getValue(), InvoiceLine::gross),
                                        vatInPln(rate.getValue())))
                        .sorted(FROM_THE_HIGHEST)
                        .toList();
        return new InvoiceTotals(
                sum(lines, line -> line.item().net()),
                sum(lines, InvoiceLine::vat),
                sum(lines, InvoiceLine::gross),
                vatInPln(lines),
                rates);
    }

    /** Either all lines have it or none. */
    private static Money vatInPln(List<InvoiceLine> lines) {
        return lines.getFirst().vatInPln() == null ? null : sum(lines, InvoiceLine::vatInPln);
    }

    private static Money sum(List<InvoiceLine> lines, Function<InvoiceLine, Money> amount) {
        return Money.sum(lines.stream().map(amount));
    }
}
