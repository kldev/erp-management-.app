import type { OrderStatus } from "#/api/generated/models";

/** In the order in which an order goes through them. */
export const ORDER_STATUS_NAMES: Record<OrderStatus, string> = {
	pending: "Pending",
	shipped: "Shipped",
	delivered: "Delivered",
	cancelled: "Cancelled",
};
