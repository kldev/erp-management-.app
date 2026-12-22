import { createFileRoute } from "@tanstack/react-router";
import { customerQuery } from "#/features/customers/customerQueries";
import { NewOrderPage } from "#/features/orders/NewOrderPage";
import { newOrderSearchSchema } from "#/features/orders/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/orders_/new")({
	staticData: {
		title: "New order",
		group: "Sales",
		parent: { title: "Orders", to: "/orders" },
		permission: "orders.manage",
	},
	validateSearch: newOrderSearchSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps: { customerId } }) =>
		loadPage(queryClient, "orders.manage", async () => {
			// Without this customer the person chooses another one.
			await (customerId && queryClient.query(customerQuery(customerId)).catch(() => undefined));
		}),
	component: NewOrderRoute,
});

function NewOrderRoute() {
	const { customerId } = Route.useSearch();
	return <NewOrderPage key={customerId} customerId={customerId} />;
}
