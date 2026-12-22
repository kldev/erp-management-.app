package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PurchaseReadIT extends PurchasesSupport {

    @Test
    void showsADraftWithACopyOfItsProducts() throws Exception {
        var created = json(create(purchase(line(lamp, 100, "80"), line(chair, 10, "200"))));
        // The copy stays, and only the current name of the supplier is shown.
        ADMIN.sql("update app.products set name = 'Nowa', sku = 'X', active = false where id = ?")
                .param(lamp)
                .update();
        ADMIN.sql("update app.suppliers set name = 'Światło Plus'").update();

        var shown = json(call(key, "GET", path(created)));

        assertThat(shown.get("number")).isEqualTo(created.get("number"));
        assertThat(shown.get("status").asString()).isEqualTo("draft");
        assertThat(shown.get("supplierId").asString()).isEqualTo(supplier.toString());
        assertThat(shown.get("supplierName").asString()).isEqualTo("Światło Plus");
        assertThat(shown.at("/author/id").asString()).isEqualTo(jan.toString());
        assertThat(shown.at("/author/name").asString()).isNotBlank();
        assertThat(shown.get("lines").toString())
                .isEqualTo(
                        """
                        [{"productId":"%s","sku":"LMP-001","productName":"Lampa biurkowa",\
                        "vatCategory":"standard","quantity":100,\
                        "unitCost":{"amount":"80.00","currency":"PLN"},\
                        "net":{"amount":"8000.00","currency":"PLN"},"productActive":false},\
                        {"productId":"%s","sku":"KRZ-001","productName":"Krzesło",\
                        "vatCategory":"standard","quantity":10,\
                        "unitCost":{"amount":"200.00","currency":"PLN"},\
                        "net":{"amount":"2000.00","currency":"PLN"},"productActive":true}]\
                        """
                                .formatted(lamp, chair));
        assertThat(shown.at("/netTotal/amount").asString()).isEqualTo("10000.00");
        assertThat(shown.get("needsAnotherApprover").asBoolean()).isTrue();
        for (var move : List.of("submittedAt", "approval", "receipt", "cancelledAt")) {
            assertThat(shown.get(move).isNull()).as(move).isTrue();
        }
        assertThat(shown.get("version").asLong()).isEqualTo(1);
    }

    @Test
    void showsWhoApprovedAndReceivedIt() throws Exception {
        var created = json(create(purchase(line(lamp, 1, "80"))));
        var adam = addAccount("adam@example.com", "purchasing");
        var olga = addAccount("olga@example.com", "warehouse");
        ADMIN.sql("update app.accounts set name = 'Adam Król' where id = ?").param(adam).update();
        ADMIN.sql("update app.accounts set name = 'Olga Sowa' where id = ?").param(olga).update();
        ADMIN.sql(
                        """
                        update app.purchase_orders set status = 'received', submitted_at = now(),
                            approved_by = ?, approved_at = '2026-10-05T10:00:00Z',
                            received_by = ?, received_at = '2026-10-06T10:00:00Z'
                        """)
                .params(adam, olga)
                .update();

        var shown = json(call(key, "GET", path(created)));

        assertThat(shown.get("approval").toString())
                .isEqualTo("{\"personName\":\"Adam Król\",\"at\":\"2026-10-05T10:00:00Z\"}");
        assertThat(shown.get("receipt").toString())
                .isEqualTo("{\"personName\":\"Olga Sowa\",\"at\":\"2026-10-06T10:00:00Z\"}");
        assertThat(shown.get("submittedAt").isNull()).isFalse();
        assertThat(shown.get("needsAnotherApprover").asBoolean()).isFalse();
    }

    @Test
    void listsFromTheNewestAndFilters() throws Exception {
        var furniture = SupplierRows.addSupplier("Meble Podhale", "0001000114");
        var first = json(create(purchase(line(lamp, 1, "80"))));
        var second = json(create(purchase(line(lamp, 2, "80"))));
        var third =
                json(
                        create(
                                purchase(line(chair, 3, "380"))
                                        .put("supplierId", furniture.toString())));
        ADMIN.sql(
                        "update app.purchase_orders set status = 'submitted', submitted_at = now()"
                                + " where number = ?")
                .param(number(second))
                .update();

        assertThat(listed("")).containsExactly(number(third), number(second), number(first));
        assertThat(listed("?search=podhale")).containsExactly(number(third));
        assertThat(listed("?search=" + number(first).toLowerCase())).containsExactly(number(first));
        assertThat(listed("?search=%25")).isEmpty();
        assertThat(listed("?status=draft")).containsExactly(number(third), number(first));
        assertThat(listed("?supplierId=" + supplier))
                .containsExactly(number(second), number(first));
        assertThat(listed("?status=submitted&supplierId=" + furniture)).isEmpty();
        assertThat(listed("?size=2&page=1")).containsExactly(number(first));
        var page = json(call(key, "GET", PURCHASES + "?size=2"));
        assertThat(page.get("hasMore").asBoolean()).isTrue();
        assertThat(page.at("/items/0/supplierName").asString()).isEqualTo("Meble Podhale");
        assertThat(page.at("/items/0/netTotal/amount").asString()).isEqualTo("1140.00");
    }

    @Test
    void refusesWrongFiltersAndAnUnknownPurchase() throws Exception {
        assertInvalid(
                call(key, "GET", PURCHASES + "?status=pending&search=" + "a".repeat(201)),
                "search general.too_long",
                "status general.invalid_format");
        assertInvalid(
                call(key, "GET", PURCHASES + "?supplierId=x"), "supplierId general.invalid_format");
        assertInvalid(call(key, "GET", PURCHASES + "?size=101"), "size general.out_of_range");
        assertRefused(
                call(key, "GET", PURCHASES + "/" + UUID.randomUUID()), 404, "general.not_found");
    }

    @Test
    void theWarehouseReadsAndSalesAndFinanceSeeNothing() throws Exception {
        var purchase = json(create(purchase(line(lamp, 1, "80"))));
        for (var role : List.of("warehouse", "sales", "finance")) {
            addAccount(role + "@example.com", role);
        }
        var olga = signIn("warehouse@example.com");
        for (var path : List.of(PURCHASES, path(purchase))) {
            assertThat(call(olga, "GET", path).statusCode()).isEqualTo(200);
            for (var role : List.of("sales", "finance")) {
                assertRefused(
                        call(signIn(role + "@example.com"), "GET", path),
                        403,
                        "general.not_allowed");
            }
            assertRefused(call(null, "GET", path), 401, "general.not_signed_in");
        }
    }

    private List<String> listed(String query) throws Exception {
        return json(call(key, "GET", PURCHASES + query))
                .get("items")
                .valueStream()
                .map(PurchasesSupport::number)
                .toList();
    }
}
