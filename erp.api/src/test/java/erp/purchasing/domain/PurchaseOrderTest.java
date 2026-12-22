package erp.purchasing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Address;
import erp.shared.domain.CountryCode;
import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.Money;
import erp.shared.domain.Result;
import erp.shared.domain.TaxNumber;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PurchaseOrderTest {

    private static final UUID ID = new UUID(0, 1);
    private static final UUID JAN = new UUID(0, 2);
    private static final UUID ADAM = new UUID(0, 3);
    private static final Money LIMIT = pln("10000.00");
    private static final Optional<ExchangeRate> NO_RATE = Optional.empty();
    private static final ExchangeRate RATE =
            new ExchangeRate(
                    Currency.EUR,
                    new BigDecimal("4.3"),
                    "246/A/NBP/2026",
                    LocalDate.of(2026, 12, 18));
    private static final Supplier LIGHT = supplier(4, true);
    private static final PurchasedProduct LAMP = product(5, "LMP-001", true);
    private static final PurchasedProduct CHAIR = product(6, "KRZ-001", true);
    private static final PurchasedProduct OLD_LAMP = product(7, "LMP-004", false);

    @Test
    void aNewPurchaseIsADraftWithACopyOfTheProducts() {
        var purchase = value(create(LIGHT, line(LAMP, 100, "80.00"), line(CHAIR, 3, "0.05")));

        assertThat(purchase)
                .isEqualTo(
                        new PurchaseOrder(
                                ID,
                                null,
                                LIGHT.id(),
                                PurchaseOrderStatus.DRAFT,
                                JAN,
                                null,
                                List.of(
                                        saved(LAMP, 100, "80.00", "8000.00"),
                                        saved(CHAIR, 3, "0.05", "0.15")),
                                1));
        assertThat(purchase.netTotal()).isEqualTo(pln("8000.15"));
    }

    @Test
    void everythingInANewPurchaseIsActive() {
        assertRefused(
                create(supplier(4, false), line(OLD_LAMP, 1, "1.00")),
                "purchase_order.supplier_inactive");
        assertRefused(
                create(LIGHT, line(LAMP, 1, "1.00"), line(OLD_LAMP, 1, "1.00")),
                "purchase_order.product_inactive");
    }

    /** Every move from every status. A repeated one is a success that changes nothing. */
    @ParameterizedTest
    @CsvSource({
        "DRAFT, SUBMITTED, SUBMITTED",
        "DRAFT, APPROVED, purchase_order.not_submitted",
        "DRAFT, RECEIVED, purchase_order.not_approved",
        "DRAFT, CANCELLED, CANCELLED",
        "SUBMITTED, SUBMITTED, SUBMITTED",
        "SUBMITTED, APPROVED, APPROVED",
        "SUBMITTED, RECEIVED, purchase_order.not_approved",
        "SUBMITTED, CANCELLED, CANCELLED",
        "APPROVED, SUBMITTED, purchase_order.not_draft",
        "APPROVED, APPROVED, APPROVED",
        "APPROVED, RECEIVED, RECEIVED",
        "APPROVED, CANCELLED, CANCELLED",
        "RECEIVED, SUBMITTED, purchase_order.not_draft",
        "RECEIVED, APPROVED, purchase_order.not_submitted",
        "RECEIVED, RECEIVED, RECEIVED",
        "RECEIVED, CANCELLED, purchase_order.already_received",
        "CANCELLED, SUBMITTED, purchase_order.not_draft",
        "CANCELLED, APPROVED, purchase_order.not_submitted",
        "CANCELLED, RECEIVED, purchase_order.not_approved",
        "CANCELLED, CANCELLED, CANCELLED",
    })
    void aPurchaseMovesOnlyForward(
            PurchaseOrderStatus from, PurchaseOrderStatus to, String expected) {
        var purchase = purchase(from, 1, "80.00");
        var result =
                switch (to) {
                    case SUBMITTED -> purchase.submit(LIGHT, products(), NO_RATE);
                    case APPROVED -> purchase.approve(ADAM, LIMIT);
                    case RECEIVED -> purchase.receive();
                    case CANCELLED -> purchase.cancel();
                    case DRAFT -> throw new IllegalArgumentException();
                };

        switch (result) {
            case Result.Ok<PurchaseOrder>(var moved) ->
                    assertThat(moved)
                            .isEqualTo(purchase(PurchaseOrderStatus.valueOf(expected), 1, "80.00"));
            case Result.Refused<PurchaseOrder>(var refusal) ->
                    assertThat(refusal.code()).isEqualTo(expected);
        }
    }

    @ParameterizedTest
    @CsvSource({"SUBMITTED", "APPROVED", "RECEIVED", "CANCELLED"})
    void onlyADraftIsChangedAndDeleted(PurchaseOrderStatus status) {
        var purchase = purchase(status, 1, "80.00");

        // Also the same content, because there is no draft to save.
        assertRefused(
                purchase.change(ADAM, content(line(LAMP, 1, "80.00")), LIGHT, products()),
                "purchase_order.not_draft");
        assertRefused(purchase.delete(), "purchase_order.not_draft");
    }

    @Test
    void aDraftIsDeleted() {
        var draft = purchase(PurchaseOrderStatus.DRAFT, 1, "80.00");

        assertThat(draft.delete()).isEqualTo(Result.ok(draft));
    }

    @Test
    void everythingInASubmittedPurchaseIsActive() {
        var draft = purchase(PurchaseOrderStatus.DRAFT, 1, "80.00");
        var withoutLamps = Map.of(LAMP.id(), product(5, "LMP-001", false));

        assertRefused(
                draft.submit(supplier(4, false), products(), NO_RATE),
                "purchase_order.supplier_inactive");
        assertRefused(
                draft.submit(LIGHT, withoutLamps, NO_RATE), "purchase_order.product_inactive");
        // A repeated request does not ask again.
        var submitted = purchase(PurchaseOrderStatus.SUBMITTED, 1, "80.00");
        assertThat(submitted.submit(supplier(4, false), withoutLamps, NO_RATE))
                .isEqualTo(Result.ok(submitted));
    }

    @ParameterizedTest
    @CsvSource({
        "1, 9999.99, true",
        "1, 10000.00, false",
        "125, 80.00, false",
        "150, 80.00, false",
    })
    void theAuthorApprovesOnlyBelowTheLimit(int quantity, String cost, boolean allowed) {
        var submitted = purchase(PurchaseOrderStatus.SUBMITTED, quantity, cost);
        var approved = Result.ok(purchase(PurchaseOrderStatus.APPROVED, quantity, cost));

        assertThat(PurchaseOrder.needsAnotherPerson(submitted.netTotal(), LIMIT))
                .isEqualTo(!allowed);
        assertThat(submitted.approve(ADAM, LIMIT)).isEqualTo(approved);
        if (allowed) {
            assertThat(submitted.approve(JAN, LIMIT)).isEqualTo(approved);
        } else {
            assertRefused(submitted.approve(JAN, LIMIT), "purchase_order.author_cannot_approve");
        }
    }

    @Test
    void aRepeatedApprovalDoesNotAskWhoTheAuthorIs() {
        var approved = purchase(PurchaseOrderStatus.APPROVED, 150, "80.00");

        assertThat(approved.approve(JAN, LIMIT)).isEqualTo(Result.ok(approved));
    }

    /** 9999.99 and 10000.04 PLN. */
    @ParameterizedTest
    @CsvSource({"2325.58, true", "2325.59, false", "3000.00, false"})
    void theLimitCountsInPlnAtTheRateOfTheSubmission(String cost, boolean allowed) {
        var draft = inEuro(cost);
        assertRefused(draft.submit(LIGHT, products(), NO_RATE), "tax.exchange_rate_missing");
        assertRefused(
                draft.submit(supplier(4, false), products(), NO_RATE),
                "purchase_order.supplier_inactive");
        var submitted = value(draft.submit(LIGHT, products(), Optional.of(RATE)));

        assertThat(submitted.exchangeRate()).isEqualTo(RATE);
        assertThat(submitted.submit(LIGHT, products(), NO_RATE)).isEqualTo(Result.ok(submitted));
        assertThat(value(submitted.approve(ADAM, LIMIT)).exchangeRate()).isEqualTo(RATE);
        if (allowed) {
            value(submitted.approve(JAN, LIMIT));
        } else {
            assertRefused(submitted.approve(JAN, LIMIT), "purchase_order.author_cannot_approve");
        }
    }

    @Test
    void anotherCurrencyIsAnotherContent() {
        var draft = purchase(PurchaseOrderStatus.DRAFT, 1, "80.00");

        var changed = value(draft.change(ADAM, content(euroLine("80.00")), LIGHT, products()));

        assertThat(changed.authorId()).isEqualTo(ADAM);
        assertThat(changed.currency()).isEqualTo(Currency.EUR);
    }

    @Test
    void whoeverChangesTheContentBecomesTheAuthor() {
        var draft = purchase(PurchaseOrderStatus.DRAFT, 100, "80.00");

        var changed =
                value(draft.change(ADAM, content(line(LAMP, 150, "80.00")), LIGHT, products()));

        assertThat(changed)
                .isEqualTo(
                        new PurchaseOrder(
                                ID,
                                draft.number(),
                                LIGHT.id(),
                                PurchaseOrderStatus.DRAFT,
                                ADAM,
                                null,
                                List.of(saved(LAMP, 150, "80.00", "12000.00")),
                                draft.version()));
        var submitted = value(changed.submit(LIGHT, products(), NO_RATE));
        assertRefused(submitted.approve(ADAM, LIMIT), "purchase_order.author_cannot_approve");
        assertThat(value(submitted.approve(JAN, LIMIT)).status())
                .isEqualTo(PurchaseOrderStatus.APPROVED);
    }

    @Test
    void everyPartOfTheContentCounts() {
        var draft = purchase(PurchaseOrderStatus.DRAFT, 1, "80.00");
        var other = supplier(8, true);
        var otherSupplier = new PurchaseOrderDraft(other.id(), List.of(line(LAMP, 1, "80.00")));

        assertThat(value(draft.change(ADAM, otherSupplier, other, products())).authorId())
                .isEqualTo(ADAM);
        for (var line :
                List.of(line(CHAIR, 1, "80.00"), line(LAMP, 2, "80.00"), line(LAMP, 1, "80.01"))) {
            assertThat(value(draft.change(ADAM, content(line), LIGHT, products())).authorId())
                    .isEqualTo(ADAM);
        }
    }

    /** Also when it could not be saved as new any more. */
    @Test
    void theSameContentChangesNothing() {
        var draft = purchase(PurchaseOrderStatus.DRAFT, 1, "80.00");
        var renamed =
                Map.of(
                        LAMP.id(),
                        new PurchasedProduct(
                                LAMP.id(), "LMP-1", "Other", VatCategory.STANDARD, false));

        assertThat(draft.change(ADAM, content(line(LAMP, 1, "80")), supplier(4, false), renamed))
                .isEqualTo(Result.ok(draft));
    }

    @Test
    void aChangeNeedsAnActiveSupplierAndProducts() {
        var draft = purchase(PurchaseOrderStatus.DRAFT, 1, "80.00");

        assertRefused(
                draft.change(ADAM, content(line(LAMP, 2, "80.00")), supplier(4, false), products()),
                "purchase_order.supplier_inactive");
        assertRefused(
                draft.change(ADAM, content(line(OLD_LAMP, 1, "80.00")), LIGHT, products()),
                "purchase_order.product_inactive");
    }

    private static Result<PurchaseOrder> create(
            Supplier supplier, PurchaseOrderLineDraft... lines) {
        return PurchaseOrder.create(ID, JAN, content(lines), supplier, products());
    }

    /** Lamps from the usual supplier, written by Jan. */
    private static PurchaseOrder purchase(PurchaseOrderStatus status, int quantity, String cost) {
        var net = pln(cost).times(BigDecimal.valueOf(quantity)).amount().toPlainString();
        return new PurchaseOrder(
                ID,
                "PO-2026-00001",
                LIGHT.id(),
                status,
                JAN,
                null,
                List.of(saved(LAMP, quantity, cost, net)),
                7);
    }

    /** One lamp, a draft of Jan. */
    private static PurchaseOrder inEuro(String cost) {
        return value(create(LIGHT, euroLine(cost)));
    }

    private static PurchaseOrderLineDraft euroLine(String cost) {
        return new PurchaseOrderLineDraft(
                LAMP.id(), 1, new Money(new BigDecimal(cost), Currency.EUR));
    }

    private static PurchaseOrderDraft content(PurchaseOrderLineDraft... lines) {
        return new PurchaseOrderDraft(LIGHT.id(), List.of(lines));
    }

    private static PurchaseOrderLineDraft line(
            PurchasedProduct product, int quantity, String cost) {
        return new PurchaseOrderLineDraft(product.id(), quantity, pln(cost));
    }

    private static PurchaseOrderLine saved(
            PurchasedProduct product, int quantity, String cost, String net) {
        return new PurchaseOrderLine(
                product.id(),
                product.sku(),
                product.name(),
                product.vatCategory(),
                quantity,
                pln(cost),
                pln(net));
    }

    private static Map<UUID, PurchasedProduct> products() {
        return Map.of(LAMP.id(), LAMP, CHAIR.id(), CHAIR, OLD_LAMP.id(), OLD_LAMP);
    }

    private static PurchasedProduct product(int id, String sku, boolean active) {
        return new PurchasedProduct(
                new UUID(0, id), sku, "Product " + sku, VatCategory.STANDARD, active);
    }

    private static Supplier supplier(int id, boolean active) {
        var details =
                new SupplierDetails(
                        new SupplierIdentity(
                                "Światło", new TaxNumber(CountryCode.POLAND, "1234563218")),
                        "",
                        "",
                        new Address("Jasna 5", "40-001", "Katowice", CountryCode.POLAND));
        return new Supplier(new UUID(0, id), details, active, 1);
    }

    private static PurchaseOrder value(Result<PurchaseOrder> result) {
        assertThat(result).isInstanceOf(Result.Ok.class);
        return ((Result.Ok<PurchaseOrder>) result).value();
    }

    private static void assertRefused(Result<PurchaseOrder> result, String code) {
        assertThat(result)
                .isInstanceOfSatisfying(
                        Result.Refused.class,
                        refused -> assertThat(refused.refusal().code()).isEqualTo(code));
    }

    private static Money pln(String amount) {
        return new Money(new BigDecimal(amount), Currency.PLN);
    }
}
