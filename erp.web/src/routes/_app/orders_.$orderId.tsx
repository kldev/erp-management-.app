import { createFileRoute, notFound } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { orderIdSchema } from "#/features/orders/schemas";
import { NotReadyPage } from "#/features/shell/NotReadyPage";

export const Route = createFileRoute("/_app/orders_/$orderId")({
	staticData: {
		title: "Order",
		group: "Sales",
		parent: { title: "Orders", to: "/orders" },
		permission: "orders.read",
	},
	beforeLoad: ({ params }) => {
		if (!orderIdSchema.safeParse(params.orderId).success) {
			throw notFound();
		}
	},
	notFoundComponent: NotFoundPage,
	component: NotReadyPage,
});
