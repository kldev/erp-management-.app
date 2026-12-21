import { createFileRoute } from "@tanstack/react-router";
import { NewOrderPage } from "#/features/orders/NewOrderPage";

export const Route = createFileRoute("/_app/orders_/new")({
	staticData: {
		title: "New order",
		group: "Sales",
		parent: { title: "Orders", to: "/orders" },
		permission: "orders.manage",
	},
	component: NewOrderPage,
});
