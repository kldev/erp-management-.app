package erp.invoicing.domain;

import static erp.shared.domain.VatNumberStatus.INVALID;
import static erp.shared.domain.VatNumberStatus.NOT_CHECKED;
import static erp.shared.domain.VatNumberStatus.VALID;
import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Address;
import erp.shared.domain.CountryCode;
import erp.shared.domain.Currency;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Money;
import erp.shared.domain.Refusal;
import erp.shared.domain.Result;
import erp.shared.domain.TaxBasis;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxNumber;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.VatCategory;
import erp.shared.domain.VatNumberStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class InvoiceTest {

    private static final UUID ID = new UUID(0, 1);
    private static final UUID ORDER = new UUID(0, 2);
    private static final UUID CUSTOMER = new UUID(0, 3);
    private static final UUID OTHER_CUSTOMER = new UUID(0, 4);
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 9);
    private static final LocalDate DUE = LocalDate.of(2026, 10, 23);
    private static final Optional<ExchangeRate> NO_RATE = Optional.empty();

    private static final Map<VatCategory, TaxDecision> TAXES =
            Map.of(
                    VatCategory.STANDARD, tax("23"),
                    VatCategory.REDUCED, tax("8"),
                    VatCategory.SUPER_REDUCED, tax("5"),
                    VatCategory.ZERO, tax("0"));

    private static final Buyer BUYER =
            new Buyer(
                    CustomerKind.COMPANY,
                    "Biuro Plus",
                    new TaxNumber(CountryCode.POLAND, "0001000114"),
                    new Address("Długa 14", "31-147", "Kraków", CountryCode.POLAND));

    /** 30 × 129.99 less 10%, counted by the order. */
    private static final InvoiceItem LAMPS =
            new InvoiceItem(
                    "LMP-001",
                    "Lampa biurkowa",
                    VatCategory.STANDARD,
                    30,
                    pln("129.99"),
                    BigDecimal.TEN,
                    pln("3509.73"));

    @Test
    void anInvoiceTakesTheLinesOfItsOrderAndAddsVat() {
        var invoice = ok(fromOrder(order(false), false));

        assertThat(invoice.status()).isEqualTo(InvoiceStatus.DRAFT);
        assertThat(invoice.orderId()).isEqualTo(ORDER);
        assertThat(invoice.customerId()).isEqualTo(CUSTOMER);
        assertThat(invoice.number()).isNull();
        assertThat(invoice.lines())
                .containsExactly(
                        new InvoiceLine(LAMPS, tax("23"), pln("807.24"), pln("4316.97"), null));
        assertThat(invoice.totals().gross()).isEqualTo(pln("4316.97"));
    }

    @Test
    void anOrderIsInvoicedOnceAndNeverWhenCancelled() {
        assertRefused(fromOrder(order(false), true), InvoiceErrors.ORDER_ALREADY_INVOICED);
        assertRefused(fromOrder(order(true), false), InvoiceErrors.ORDER_CANCELLED);
    }

    /** VAT of the sum would be 0.77. */
    @Test
    void vatIsRoundedOnEachLine() {
        var line = item(VatCategory.STANDARD, "1.11");

        var totals = withoutOrder(line, line, line).totals();

        assertThat(totals.net()).isEqualTo(pln("3.33"));
        assertThat(totals.vat()).isEqualTo(pln("0.78"));
        assertThat(totals.gross()).isEqualTo(pln("4.11"));
    }

    @ParameterizedTest
    @CsvSource({
        "0.02, STANDARD, 0.00",
        "0.50, STANDARD, 0.12",
        "0.10, SUPER_REDUCED, 0.01",
        "0.09, SUPER_REDUCED, 0.00",
        "100.00, ZERO, 0.00",
        "9999999990000.00, STANDARD, 2299999997700.00",
    })
    void halvesOfVatGoUp(String net, VatCategory category, String vat) {
        assertThat(InvoiceLine.of(item(category, net), TAXES.get(category)).vat())
                .isEqualTo(pln(vat));
    }

    @Test
    void ratesAreSummedFromTheHighest() {
        var totals =
                withoutOrder(
                                item(VatCategory.ZERO, "10.00"),
                                item(VatCategory.REDUCED, "20.00"),
                                item(VatCategory.STANDARD, "100.00"),
                                item(VatCategory.SUPER_REDUCED, "30.00"),
                                item(VatCategory.STANDARD, "50.00"))
                        .totals();

        assertThat(totals)
                .isEqualTo(
                        new InvoiceTotals(
                                pln("210.00"),
                                pln("37.60"),
                                pln("247.60"),
                                null,
                                List.of(
                                        sum("23", "150.00", "34.50", "184.50"),
                                        sum("8", "20.00", "1.60", "21.60"),
                                        sum("5", "30.00", "1.50", "31.50"),
                                        sum("0", "10.00", "0.00", "10.00"))));
    }

    @Test
    void onlyAnActiveCustomerGetsAnInvoiceWithoutAnOrder() {
        assertRefused(
                Invoice.withoutOrder(ID, draft(CUSTOMER), false, TAXES),
                InvoiceErrors.CUSTOMER_INACTIVE);
    }

    @Test
    void aDraftChangesAsAWhole() {
        var invoice = withoutOrder(item(VatCategory.STANDARD, "100.00"));
        var content =
                new InvoiceDraft(
                        OTHER_CUSTOMER,
                        DUE.plusDays(7),
                        List.of(item(VatCategory.REDUCED, "20.00")));

        var changed = ok(invoice.change(content, true, TAXES));

        assertThat(changed.customerId()).isEqualTo(OTHER_CUSTOMER);
        assertThat(changed.dueDate()).isEqualTo(DUE.plusDays(7));
        assertThat(changed.totals().gross()).isEqualTo(pln("21.60"));
        assertThat(changed.version()).isEqualTo(invoice.version());
    }

    @Test
    void aCustomerDeactivatedLaterStaysButCannotBeChosen() {
        var invoice = withoutOrder(item(VatCategory.STANDARD, "100.00"));

        ok(invoice.change(draft(CUSTOMER), false, TAXES));
        assertRefused(
                invoice.change(draft(OTHER_CUSTOMER), false, TAXES),
                InvoiceErrors.CUSTOMER_INACTIVE);
    }

    @Test
    void onlyTheDueDateOfAnInvoiceFromAnOrderChanges() {
        var invoice = ok(fromOrder(order(false), false));

        assertRefused(invoice.change(draft(CUSTOMER), true, TAXES), InvoiceErrors.LINES_FROM_ORDER);
        var changed = ok(invoice.changeDueDate(DUE.plusDays(1)));
        assertThat(changed.dueDate()).isEqualTo(DUE.plusDays(1));
        assertThat(changed.lines()).isEqualTo(invoice.lines());
        assertThat(changed.orderId()).isEqualTo(ORDER);
    }

    @ParameterizedTest
    @EnumSource(names = "DRAFT", mode = EnumSource.Mode.EXCLUDE)
    void onlyADraftChangesOrDisappears(InvoiceStatus status) {
        var invoice = invoice(status);

        assertRefused(invoice.change(draft(CUSTOMER), true, TAXES), InvoiceErrors.NOT_DRAFT);
        assertRefused(invoice.changeDueDate(DUE), InvoiceErrors.NOT_DRAFT);
        assertRefused(invoice.delete(), InvoiceErrors.NOT_DRAFT);
    }

    @Test
    void sendingKeepsTheBuyerAndTheRatesOfTheDay() {
        var invoice = ok(fromOrder(order(false), false));

        var sent =
                ok(
                        invoice.send(
                                TODAY,
                                BUYER,
                                TaxedSale.inPoland(),
                                Map.of(VatCategory.STANDARD, tax("24")),
                                NO_RATE));

        assertThat(sent.status()).isEqualTo(InvoiceStatus.SENT);
        assertThat(sent.issueDate()).isEqualTo(TODAY);
        assertThat(sent.buyer()).isEqualTo(BUYER);
        assertThat(sent.items()).isEqualTo(invoice.items());
        // 3509.73 × 24% = 842.3352
        assertThat(sent.totals().vat()).isEqualTo(pln("842.34"));
    }

    @Test
    void sendingInEuroNeedsARateAndAddsVatInPln() {
        var net = new Money(new BigDecimal("816.21"), Currency.EUR);
        var item =
                new InvoiceItem(null, "Lampy", VatCategory.STANDARD, 1, net, BigDecimal.ZERO, net);
        var invoice = withoutOrder(item, item);
        var rate = new ExchangeRate(Currency.EUR, new BigDecimal("4.3"), "1/A/NBP/2026", TODAY);

        assertThat(invoice.totals().vatInPln()).isNull();
        assertRefused(
                invoice.send(TODAY, BUYER, TaxedSale.inPoland(), TAXES, NO_RATE),
                GeneralErrors.EXCHANGE_RATE_MISSING);
        assertRefused(
                invoice.send(DUE.plusDays(1), BUYER, TaxedSale.inPoland(), TAXES, NO_RATE),
                InvoiceErrors.DUE_DATE_PASSED);
        var sent = ok(invoice.send(TODAY, BUYER, TaxedSale.inPoland(), TAXES, Optional.of(rate)));

        assertThat(sent.exchangeRate()).isEqualTo(rate);
        assertThat(sent.items()).isEqualTo(invoice.items());
        assertThat(sent.lines().getFirst().vatInPln()).isEqualTo(pln("807.24"));
        assertThat(sent.totals().vatInPln()).isEqualTo(pln("1614.48"));
        assertThat(sent.totals().rates().getFirst().vatInPln()).isEqualTo(pln("1614.48"));
    }

    @Test
    void theDueDateMayBeTodayButNotEarlier() {
        var invoice = invoice(InvoiceStatus.DRAFT);

        ok(invoice.send(DUE, BUYER, TaxedSale.inPoland(), TAXES, NO_RATE));
        assertRefused(
                invoice.send(DUE.plusDays(1), BUYER, TaxedSale.inPoland(), TAXES, NO_RATE),
                InvoiceErrors.DUE_DATE_PASSED);
    }

    /** Every move from every status. A repeated one is a success that changes nothing. */
    @ParameterizedTest
    @CsvSource({
        "DRAFT, SENT, SENT",
        "DRAFT, PAID, invoice.not_sent",
        "DRAFT, CANCELLED, CANCELLED",
        "SENT, SENT, SENT",
        "SENT, PAID, PAID",
        "SENT, CANCELLED, CANCELLED",
        "PAID, SENT, invoice.not_draft",
        "PAID, PAID, PAID",
        "PAID, CANCELLED, invoice.already_paid",
        "CANCELLED, SENT, invoice.not_draft",
        "CANCELLED, PAID, invoice.not_sent",
        "CANCELLED, CANCELLED, CANCELLED",
    })
    void anInvoiceMovesOnlyForward(InvoiceStatus from, InvoiceStatus to, String expected) {
        var invoice = invoice(from);
        // Much later, with another buyer and other rates: a repeated move must ignore them.
        var result =
                switch (to) {
                    case SENT ->
                            invoice.send(
                                    from == InvoiceStatus.DRAFT ? TODAY : DUE.plusYears(1),
                                    BUYER,
                                    TaxedSale.inPoland(),
                                    Map.of(VatCategory.STANDARD, tax("50")),
                                    NO_RATE);
                    case PAID -> invoice.pay();
                    case CANCELLED -> invoice.cancel();
                    case DRAFT -> throw new IllegalArgumentException();
                };

        switch (result) {
            case Result.Refused<Invoice>(var refusal) ->
                    assertThat(refusal.code()).isEqualTo(expected);
            case Result.Ok<Invoice>(var moved) -> {
                assertThat(moved.status().name()).isEqualTo(expected);
                if (from == to) {
                    assertThat(moved).isEqualTo(invoice);
                }
                if (from != InvoiceStatus.DRAFT) {
                    assertThat(moved.number()).isEqualTo("INV-2026-00001");
                    assertThat(moved.buyer()).isEqualTo(invoice.buyer());
                    assertThat(moved.lines()).isEqualTo(invoice.lines());
                }
            }
        }
    }

    /** What the person can put right comes first, and the exchange rate last. */
    @Test
    void anInvoiceWaitsForTheCheckOfTheVatNumber() {
        var invoice = ok(fromOrder(order(false), false));

        assertRefused(
                invoice.send(DUE.plusDays(1), BUYER, toBerlin(NOT_CHECKED), TAXES, NO_RATE),
                InvoiceErrors.DUE_DATE_PASSED);
        assertRefused(
                invoice.send(TODAY, BUYER, toBerlin(NOT_CHECKED), TAXES, NO_RATE),
                InvoiceErrors.VAT_NUMBER_NOT_CHECKED);
        // Also a negative result is enough: then the VAT is Polish.
        ok(invoice.send(TODAY, BUYER, toBerlin(INVALID), TAXES, NO_RATE));
        var sent = ok(invoice.send(TODAY, BUYER, toBerlin(VALID), TAXES, NO_RATE));
        assertThat(ok(sent.send(DUE.plusDays(1), BUYER, toBerlin(NOT_CHECKED), TAXES, NO_RATE)))
                .isEqualTo(sent);
    }

    /** A company may be changed to a person after the goods were ordered. */
    @Test
    void aPersonAbroadGetsNoInvoice() {
        var sale = new TaxedSale(new CountryCode("DE"), CustomerKind.PERSON, null, NOT_CHECKED);

        assertRefused(
                Invoice.fromOrder(ID, order(false), false, DUE, sale, Map.of()),
                InvoiceErrors.COUNTRY_NOT_SUPPORTED);
        var invoice = ok(fromOrder(order(false), false));
        assertRefused(
                invoice.send(TODAY, BUYER, sale, Map.of(), NO_RATE),
                InvoiceErrors.COUNTRY_NOT_SUPPORTED);
        var sent = ok(invoice.send(TODAY, BUYER, TaxedSale.inPoland(), TAXES, NO_RATE));
        assertThat(ok(sent.send(TODAY, BUYER, sale, Map.of(), NO_RATE))).isEqualTo(sent);
    }

    private static TaxedSale toBerlin(VatNumberStatus status) {
        var germany = new CountryCode("DE");
        return new TaxedSale(germany, CustomerKind.COMPANY, germany, status);
    }

    private static Result<Invoice> fromOrder(OrderToInvoice order, boolean alreadyInvoiced) {
        return Invoice.fromOrder(ID, order, alreadyInvoiced, DUE, TaxedSale.inPoland(), TAXES);
    }

    private static OrderToInvoice order(boolean cancelled) {
        return new OrderToInvoice(ORDER, CUSTOMER, cancelled, CountryCode.POLAND, List.of(LAMPS));
    }

    private static Invoice withoutOrder(InvoiceItem... items) {
        return ok(
                Invoice.withoutOrder(
                        ID, new InvoiceDraft(CUSTOMER, DUE, List.of(items)), true, TAXES));
    }

    private static InvoiceDraft draft(UUID customer) {
        return new InvoiceDraft(
                customer, DUE, Collections.nCopies(2, item(VatCategory.STANDARD, "5.00")));
    }

    /** As read from the database: everything after a draft has a number. */
    private static Invoice invoice(InvoiceStatus status) {
        var draft = status == InvoiceStatus.DRAFT;
        return new Invoice(
                ID,
                draft ? null : "INV-2026-00001",
                null,
                CUSTOMER,
                status,
                CountryCode.POLAND,
                draft ? null : TODAY,
                DUE,
                draft ? null : BUYER,
                null,
                InvoiceLine.of(List.of(LAMPS), TAXES),
                3);
    }

    private static InvoiceItem item(VatCategory category, String net) {
        return new InvoiceItem(null, "Montaż", category, 1, pln(net), BigDecimal.ZERO, pln(net));
    }

    private static InvoiceTotals.OfRate sum(String rate, String net, String vat, String gross) {
        return new InvoiceTotals.OfRate(tax(rate), pln(net), pln(vat), pln(gross), null);
    }

    private static TaxDecision tax(String rate) {
        return new TaxDecision(new BigDecimal(rate), CountryCode.POLAND, TaxBasis.DOMESTIC);
    }

    private static Money pln(String amount) {
        return new Money(new BigDecimal(amount), Currency.PLN);
    }

    private static Invoice ok(Result<Invoice> result) {
        assertThat(result).isInstanceOf(Result.Ok.class);
        return ((Result.Ok<Invoice>) result).value();
    }

    private static void assertRefused(Result<Invoice> result, Refusal refusal) {
        assertThat(result).isEqualTo(Result.refused(refusal));
    }
}
