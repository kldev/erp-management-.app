package erp.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.sales.CustomerRows;
import erp.testing.OutsideServer;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** The whole way with the real job, which here runs all the time. */
@DirtiesContext
class BuyersOfDraftsIT extends InvoicesSupport {

    private static final String VALID = "{\"countryCode\":\"DE\",\"valid\":true}";
    private static final String FAILURE =
            "{\"actionSucceed\":false,\"errorWrappers\":[{\"error\":\"MS_UNAVAILABLE\"}]}";

    private static final OutsideServer VIES = new OutsideServer();
    private static final OutsideServer NBP = new OutsideServer();

    @DynamicPropertySource
    static void outsideServices(DynamicPropertyRegistry registry) {
        registry.add("erp.vies-url", VIES::url);
        registry.add("erp.vat-numbers.first-check-after", () -> "0s");
        registry.add("erp.vat-numbers.check-every", () -> "100ms");
        registry.add("erp.vat-numbers.ask-again-after", () -> "200ms");
        // Always without a rate, so it is asked for again and again.
        registry.add("erp.nbp-url", NBP::url);
        registry.add("erp.exchange-rates.first-check-after", () -> "0s");
        registry.add("erp.exchange-rates.check-every", () -> "100ms");
    }

    @AfterAll
    static void stopServers() {
        VIES.close();
        NBP.close();
    }

    @BeforeEach
    void viesWorks() {
        VIES.answer(200, VALID);
    }

    @Test
    void afterAFailureOfViesTheInvoiceCanBeSentByItself() throws Exception {
        VIES.answer(200, FAILURE);
        var order = orderOf("100000001", "DE");
        var path = pathOf(invoiceOrder(order));
        waitUntil(() -> askedAbout("100000001"));

        assertRefused(moveInvoice(path, "send", 1), 409, "invoice.vat_number_not_checked");
        assertThat(move(order, "ship", 2).statusCode()).isEqualTo(200);
        assertThat(rows("select number from app.invoices where number is not null")).isEmpty();

        VIES.answer(200, VALID);
        waitUntil(() -> results() == 1);

        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);
        assertThat(shown(path).at("/totals/vat/amount").asString()).isEqualTo("0.00");
    }

    @Test
    void onlyDraftsThatNeedItAreChecked() throws Exception {
        // Goods that stay in Poland, and a Polish buyer of goods that do not.
        pathOf(invoiceOrder(orderOf("200000001", "PL")));
        customer = CustomerRows.addCompany("Szkło", "PL", "5260250274");
        pathOf(invoiceOrder(orderTo("DE")));
        // From the newest draft we know that the older ones have been looked at.
        pathOf(invoiceOrder(orderOf("200000002", "DE")));

        waitUntil(() -> results() == 1);

        assertThat(rows("select number from app.vat_number_checks")).containsExactly("200000002");
        assertThat(askedAbout("200000001")).isFalse();
        assertThat(askedAbout("5260250274")).isFalse();
    }

    @Test
    void aSilentViesDoesNotHoldUpTheExchangeRate() throws Exception {
        VIES.answerAfter(Duration.ofSeconds(4), VALID);
        pathOf(invoiceOrder(orderOf("300000001", "DE")));
        waitUntil(() -> askedAbout("300000001"));

        var before = NBP.requests().size();
        waitUntil(() -> NBP.requests().size() > before + 3);

        assertThat(results()).isZero();
    }

    private JsonNode orderOf(String germanNumber, String deliveryCountry) throws Exception {
        customer = CustomerRows.addCompany("Bürobedarf " + germanNumber, "DE", germanNumber);
        return orderTo(deliveryCountry);
    }

    private JsonNode orderTo(String country) throws Exception {
        var order = order(line(lamp, 1, null));
        ((ObjectNode) order.get("deliveryAddress")).put("country", country);
        var created = create(newKey(), order.toString());
        assertThat(created.statusCode()).isEqualTo(201);
        return json(created);
    }

    private static boolean askedAbout(String number) {
        return VIES.bodies().stream().anyMatch(body -> body.contains(number));
    }

    private static int results() {
        return ADMIN.sql("select count(*) from app.vat_number_checks")
                .query(Integer.class)
                .single();
    }

    private static void waitUntil(BooleanSupplier happened) throws InterruptedException {
        var end = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (!happened.getAsBoolean()) {
            assertThat(System.nanoTime()).as("still waiting").isLessThan(end);
            Thread.sleep(20);
        }
    }
}
