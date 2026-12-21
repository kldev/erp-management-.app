import { useQuery } from "@tanstack/react-query";
import { createFileRoute, notFound, useParams } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { OrderPage } from "#/features/orders/OrderPage";
import { orderQuery } from "#/features/orders/orderQueries";
import { orderIdSchema } from "#/features/orders/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/orders_/$orderId")({
	staticData: {
		title: "Order",
		group: "Sales",
		parent: { title: "Orders", to: "/orders" },
		permission: "orders.read",
		useName: useOrderNumber,
	},
	beforeLoad: ({ params }) => {
		if (!orderIdSchema.safeParse(params.orderId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params }) =>
		loadPage(queryClient, "orders.read", () => queryClient.query(orderQuery(params.orderId))),
	notFoundComponent: NotFoundPage,
	component: OrderRoute,
});

function OrderRoute() {
	const { orderId } = Route.useParams();
	// Another order starts without the messages of this one.
	return <OrderPage key={orderId} id={orderId} />;
}

function useOrderNumber(): string | undefined {
	const { orderId = "" } = useParams({ strict: false });
	return useQuery(orderQuery(orderId)).data?.number;
}
