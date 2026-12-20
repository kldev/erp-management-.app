package broken.orders;

/** Uses another module only through its root package, which is allowed, but closes a cycle. */
public class OrdersApi {
    broken.stock.StockApi stock;
}
