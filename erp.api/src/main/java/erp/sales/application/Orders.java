package erp.sales.application;

import erp.sales.domain.NewOrder;
import erp.sales.domain.Order;
import java.util.Optional;
import java.util.UUID;

/** Port. Methods that change data need an open write session. */
public interface Orders {

    /** An order created with this key by the current actor. Nobody finds an order of others. */
    Optional<Order> findByRequestKey(UUID requestKey);

    /** Returns the number of the order. Refused when the actor has already used the key. */
    String create(NewOrder order, UUID requestKey);
}
