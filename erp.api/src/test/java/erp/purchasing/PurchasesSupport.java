package erp.purchasing;

import static erp.catalog.CatalogRows.addCategory;
import static erp.catalog.CatalogRows.addProduct;

import erp.testing.ApiSupport;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** A buyer, a supplier and products, and requests that buy them. */
abstract class PurchasesSupport extends ApiSupport {

    static final String PURCHASES = "/api/purchases";

    UUID jan;
    String key;
    UUID supplier;
    UUID lamp;
    UUID chair;

    @BeforeEach
    void buyerSupplierAndProducts() throws Exception {
        jan = addAccount("jan@example.com", "purchasing");
        key = signIn("jan@example.com");
        supplier = SupplierRows.addSupplier("Światło", "1234563218");
        var category = addCategory("Biuro");
        lamp = addProduct("LMP-001", "Lampa biurkowa", category);
        chair = addProduct("KRZ-001", "Krzesło", category);
    }

    HttpResponse<String> create(ObjectNode purchase) throws Exception {
        return create(key, newKey(), purchase.toString());
    }

    HttpResponse<String> create(String session, String requestKey, String body) throws Exception {
        return send(
                request("POST", PURCHASES, body)
                        .header("Sec-Fetch-Site", "same-origin")
                        .header("Cookie", "erp.session=" + session)
                        .header("Idempotency-Key", requestKey));
    }

    /** Creates a draft and gives its path. */
    String draft(ObjectNode... lines) throws Exception {
        return path(json(create(purchase(lines))));
    }

    HttpResponse<String> change(String session, String path, long version, ObjectNode content)
            throws Exception {
        return call(session, "PUT", path, content.put("version", version).toString());
    }

    HttpResponse<String> move(String session, String path, String move, long version)
            throws Exception {
        return call(session, "POST", path + "/" + move, "{\"version\":" + version + "}");
    }

    JsonNode shown(String path) throws Exception {
        return json(call(key, "GET", path));
    }

    static int stockOfProduct(UUID product) {
        return ADMIN.sql(
                        "select coalesce(sum(quantity), 0) from app.stock_items where product_id = ?")
                .param(product)
                .query(Integer.class)
                .single();
    }

    ObjectNode purchase(ObjectNode... lines) {
        return lines(lines).put("supplierId", supplier.toString());
    }

    static ObjectNode lines(ObjectNode... lines) {
        var body = JSON.createObjectNode().put("currency", "PLN");
        body.putArray("lines").addAll(List.of(lines));
        return body;
    }

    static ObjectNode line(UUID product, Integer quantity, String cost) {
        var line =
                JSON.createObjectNode()
                        .put("productId", product == null ? null : product.toString())
                        .put("quantity", quantity);
        line.putObject("unitCost").put("amount", cost).put("currency", "PLN");
        return line;
    }

    static String path(JsonNode purchase) {
        return PURCHASES + "/" + purchase.get("id").asString();
    }

    static String number(JsonNode purchase) {
        return purchase.get("number").asString();
    }

    static String newKey() {
        return UUID.randomUUID().toString();
    }

    static int countPurchases() {
        return ADMIN.sql("select count(*) from app.purchase_orders").query(Integer.class).single();
    }
}
