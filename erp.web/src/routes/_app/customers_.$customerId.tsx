import { useQuery } from "@tanstack/react-query";
import { createFileRoute, notFound, useParams } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { CustomerPage } from "#/features/customers/CustomerPage";
import { customerQuery } from "#/features/customers/customerQueries";
import { customerIdSchema } from "#/features/customers/schemas";
import { latestInvoicesQuery } from "#/features/invoices/invoiceQueries";
import { latestOrdersQuery } from "#/features/orders/orderQueries";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/customers_/$customerId")({
	staticData: {
		title: "Customer",
		group: "Sales",
		parent: { title: "Customers", to: "/customers" },
		permission: "customers.read",
		useName: useCustomerName,
	},
	beforeLoad: ({ params }) => {
		if (!customerIdSchema.safeParse(params.customerId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params }) =>
		loadPage(queryClient, "customers.read", () =>
			Promise.all([
				queryClient.query(customerQuery(params.customerId)),
				// The sections of the orders and invoices show their errors themselves.
				loadPage(queryClient, "orders.read", () =>
					queryClient.query(latestOrdersQuery(params.customerId)),
				),
				loadPage(queryClient, "invoices.read", () =>
					queryClient.query(latestInvoicesQuery(params.customerId)),
				),
			]),
		),
	notFoundComponent: NotFoundPage,
	component: CustomerRoute,
});

function CustomerRoute() {
	const { customerId } = Route.useParams();
	// Another customer starts with nothing typed.
	return <CustomerPage key={customerId} id={customerId} />;
}

function useCustomerName(): string | undefined {
	const { customerId = "" } = useParams({ strict: false });
	return useQuery(customerQuery(customerId)).data?.name;
}
