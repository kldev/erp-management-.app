package erp.sales.application;

import erp.sales.domain.NewOrder;
import erp.sales.domain.Order;
import erp.sales.domain.OrderStatus;
import erp.shared.application.Chunk;
import erp.shared.domain.Money;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Port. Methods that change data need an open write session. The ones with a version return the new
 * one.
 */
public interface Orders {

    /** A null field means no filter. The text is a part of the number or of the customer's name. */
    record Filter(String text, OrderStatus status, UUID customerId) {}

    /** An order on a list, without its lines. The name of the customer is the current one. */
    record Summary(
            UUID id,
            String number,
            Instant createdAt,
            UUID customerId,
            String customerName,
            OrderStatus status,
            Money netTotal) {}

    /**
     * An order with everything a person sees on its card. Moves that have not happened are null.
     */
    record Shown(
            Order order,
            String customerName,
            Money netTotal,
            Instant createdAt,
            String createdByName,
            Instant shippedAt,
            Instant deliveredAt,
            Instant cancelledAt) {}

    Optional<Order> find(UUID id);

    Optional<Shown> show(UUID id);

    /** From the newest one. */
    Chunk<Summary> list(Filter filter, int page, int size);

    /** An order created with this key by the current actor. Nobody finds an order of others. */
    Optional<Order> findByRequestKey(UUID requestKey);

    /** Returns the number of the order. Refused when the actor has already used the key. */
    String create(NewOrder order, UUID requestKey);

    long saveShipped(Order order, long expectedVersion);

    long saveDelivered(Order order, long expectedVersion);

    long saveCancelled(Order order, long expectedVersion);
}
