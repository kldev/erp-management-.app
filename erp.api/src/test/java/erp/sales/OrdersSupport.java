package erp.sales;

import static erp.catalog.CatalogRows.addCategory;
import static erp.catalog.CatalogRows.addProduct;

import erp.testing.ApiSupport;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** A salesperson, a customer and goods in stock, and requests that order them. */
public abstract class OrdersSupport extends ApiSupport {

    protected UUID piotr;
    protected String key;
    protected UUID customer;
    protected UUID lamp;
    protected UUID chair;

    @BeforeEach
    protected void salespersonCustomerAndGoods() throws Exception {
        piotr = addAccount("piotr@example.com", "sales");
        key = signIn("piotr@example.com");
        customer = CustomerRows.addCompany("Biuro Plus", "PL", "1234563218");
        var category = addCategory("Biuro");
        lamp = addProduct("LMP-001", "Lampa biurkowa", category);
        chair = addProduct("KRZ-001", "Krzesło", category);
        fill(lamp, 100);
        fill(chair, 5);
    }

    protected HttpResponse<String> create(ObjectNode order) throws Exception {
        return create(newKey(), order.toString());
    }

    protected HttpResponse<String> create(String requestKey, String body) throws Exception {
        return create(key, requestKey, body);
    }

    protected HttpResponse<String> create(String session, String requestKey, String body)
            throws Exception {
        return send(
                request("POST", "/api/orders", body)
                        .header("Sec-Fetch-Site", "same-origin")
                        .header("Cookie", "erp.session=" + session)
                        .header("Idempotency-Key", requestKey));
    }

    protected HttpResponse<String> move(JsonNode order, String move, long version)
            throws Exception {
        return call(key, "POST", path(order) + "/" + move, "{\"version\":" + version + "}");
    }

    public static String path(JsonNode order) {
        return "/api/orders/" + order.get("id").asString();
    }

    public static String number(JsonNode order) {
        return order.get("number").asString();
    }

    protected ObjectNode order(ObjectNode... lines) {
        var order = lines(lines).put("customerId", customer.toString()).put("pickup", false);
        order.putObject("deliveryAddress")
                .put("street", "Długa 14")
                .put("postalCode", "31-147")
                .put("city", "Kraków")
                .put("country", "PL");
        return order;
    }

    public static ObjectNode lines(ObjectNode... lines) {
        var body = JSON.createObjectNode().put("currency", "PLN");
        body.putArray("lines").addAll(List.of(lines));
        return body;
    }

    public static ObjectNode line(UUID product, Integer quantity, String discount) {
        return JSON.createObjectNode()
                .put("productId", product == null ? null : product.toString())
                .put("quantity", quantity)
                .put("discount", discount);
    }

    public static String newKey() {
        return UUID.randomUUID().toString();
    }

    public static void fill(UUID product, int quantity) {
        ADMIN.sql("insert into app.stock_items values (?, ?)").params(product, quantity).update();
    }

    public static int stockOfProduct(UUID product) {
        return ADMIN.sql("select quantity from app.stock_items where product_id = ?")
                .param(product)
                .query(Integer.class)
                .single();
    }

    public static List<String> rows(String select) {
        return ADMIN.sql(select).query(String.class).list();
    }
}
