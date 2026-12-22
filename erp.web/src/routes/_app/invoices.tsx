import { createFileRoute } from "@tanstack/react-router";
import { customerQuery } from "#/features/customers/customerQueries";
import { InvoicesPage } from "#/features/invoices/InvoicesPage";
import { invoicesQuery } from "#/features/invoices/invoiceQueries";
import { invoiceFiltersSchema } from "#/features/invoices/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/invoices")({
	staticData: { title: "Invoices", group: "Sales", permission: "invoices.read" },
	validateSearch: invoiceFiltersSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps }) =>
		loadPage(queryClient, "invoices.read", () => {
			const { customerId } = deps;
			return Promise.all([
				queryClient.query(invoicesQuery(deps)),
				// Only its name is missing when this fails.
				customerId && queryClient.query(customerQuery(customerId)).catch(() => undefined),
			]);
		}),
	component: InvoicesRoute,
});

function InvoicesRoute() {
	const navigate = Route.useNavigate();
	return (
		<InvoicesPage
			filters={Route.useSearch()}
			onFilter={(change, options) =>
				navigate({ search: (filters) => ({ ...filters, page: undefined, ...change }), ...options })
			}
		/>
	);
}
