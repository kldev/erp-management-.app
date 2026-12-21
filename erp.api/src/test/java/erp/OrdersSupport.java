package erp;

import static erp.CatalogRows.addCategory;
import static erp.CatalogRows.addProduct;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** A salesperson, a customer and goods in stock, and requests that order them. */
abstract class OrdersSupport extends AccountsSupport {

    UUID piotr;
    String key;
    UUID customer;
    UUID lamp;
    UUID chair;

    @BeforeEach
    void salespersonCustomerAndGoods() throws Exception {
        piotr = addAccount("piotr@example.com", "sales");
        key = signIn("piotr@example.com");
        customer = CustomerRows.addCompany("Biuro Plus", "PL", "1234563218");
        var category = addCategory("Biuro");
        lamp = addProduct("LMP-001", "Lampa biurkowa", category);
        chair = addProduct("KRZ-001", "Krzesło", category);
        fill(lamp, 100);
        fill(chair, 5);
    }

    HttpResponse<String> create(ObjectNode order) throws Exception {
        return create(newKey(), order.toString());
    }

    HttpResponse<String> create(String requestKey, String body) throws Exception {
        return create(key, requestKey, body);
    }

    HttpResponse<String> create(String session, String requestKey, String body) throws Exception {
        return send(
                request("POST", "/api/orders", body)
                        .header("Sec-Fetch-Site", "same-origin")
                        .header("Cookie", "erp.session=" + session)
                        .header("Idempotency-Key", requestKey));
    }

    HttpResponse<String> move(JsonNode order, String move, long version) throws Exception {
        return call(key, "POST", path(order) + "/" + move, "{\"version\":" + version + "}");
    }

    static String path(JsonNode order) {
        return "/api/orders/" + order.get("id").asString();
    }

    static String number(JsonNode order) {
        return order.get("number").asString();
    }

    ObjectNode order(ObjectNode... lines) {
        var order = lines(lines).put("customerId", customer.toString()).put("pickup", false);
        order.putObject("deliveryAddress")
                .put("street", "Długa 14")
                .put("postalCode", "31-147")
                .put("city", "Kraków")
                .put("country", "PL");
        return order;
    }

    static ObjectNode lines(ObjectNode... lines) {
        var body = JSON.createObjectNode();
        body.putArray("lines").addAll(List.of(lines));
        return body;
    }

    static ObjectNode line(UUID product, Integer quantity, String discount) {
        return JSON.createObjectNode()
                .put("productId", product == null ? null : product.toString())
                .put("quantity", quantity)
                .put("discount", discount);
    }

    static String newKey() {
        return UUID.randomUUID().toString();
    }

    static void fill(UUID product, int quantity) {
        ADMIN.sql("insert into app.stock_items values (?, ?)").params(product, quantity).update();
    }

    static int stockOfProduct(UUID product) {
        return ADMIN.sql("select quantity from app.stock_items where product_id = ?")
                .param(product)
                .query(Integer.class)
                .single();
    }

    static List<String> rows(String select) {
        return ADMIN.sql(select).query(String.class).list();
    }
}
