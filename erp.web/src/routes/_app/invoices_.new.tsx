import { createFileRoute } from "@tanstack/react-router";
import { customerQuery } from "#/features/customers/customerQueries";
import { NewInvoicePage } from "#/features/invoices/NewInvoicePage";
import { newInvoiceSearchSchema } from "#/features/invoices/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/invoices_/new")({
	staticData: {
		title: "New invoice",
		group: "Sales",
		parent: { title: "Invoices", to: "/invoices" },
		permission: "invoices.manage",
	},
	validateSearch: newInvoiceSearchSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps: { customerId } }) =>
		loadPage(queryClient, "invoices.manage", async () => {
			// Without this customer the person chooses another one.
			await (customerId && queryClient.query(customerQuery(customerId)).catch(() => undefined));
		}),
	component: NewInvoiceRoute,
});

function NewInvoiceRoute() {
	const { customerId } = Route.useSearch();
	return <NewInvoicePage key={customerId} customerId={customerId} />;
}
