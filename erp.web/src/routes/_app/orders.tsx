import { createFileRoute } from "@tanstack/react-router";
import { customerQuery } from "#/features/customers/customerQueries";
import { OrdersPage } from "#/features/orders/OrdersPage";
import { ordersQuery } from "#/features/orders/orderQueries";
import { orderFiltersSchema } from "#/features/orders/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/orders")({
	staticData: { title: "Orders", group: "Sales", permission: "orders.read" },
	validateSearch: orderFiltersSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps }) =>
		loadPage(queryClient, "orders.read", () => {
			const { customerId } = deps;
			return Promise.all([
				queryClient.query(ordersQuery(deps)),
				// Only its name is missing when this fails.
				customerId && queryClient.query(customerQuery(customerId)).catch(() => undefined),
			]);
		}),
	component: OrdersRoute,
});

function OrdersRoute() {
	const navigate = Route.useNavigate();
	return (
		<OrdersPage
			filters={Route.useSearch()}
			onFilter={(change, options) =>
				navigate({ search: (filters) => ({ ...filters, page: undefined, ...change }), ...options })
			}
		/>
	);
}
