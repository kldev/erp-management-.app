import { useQuery } from "@tanstack/react-query";
import { createFileRoute, notFound, useParams } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { InvoicePage } from "#/features/invoices/InvoicePage";
import { invoiceQuery } from "#/features/invoices/invoiceQueries";
import { invoiceIdSchema } from "#/features/invoices/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/invoices_/$invoiceId")({
	staticData: {
		title: "Invoice",
		group: "Sales",
		parent: { title: "Invoices", to: "/invoices" },
		permission: "invoices.read",
		useName: useInvoiceNumber,
	},
	beforeLoad: ({ params }) => {
		if (!invoiceIdSchema.safeParse(params.invoiceId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params }) =>
		loadPage(queryClient, "invoices.read", () => queryClient.query(invoiceQuery(params.invoiceId))),
	notFoundComponent: NotFoundPage,
	component: InvoiceRoute,
});

function InvoiceRoute() {
	const { invoiceId } = Route.useParams();
	// Another invoice starts without the messages of this one.
	return <InvoicePage key={invoiceId} id={invoiceId} />;
}

function useInvoiceNumber(): string | undefined {
	const { invoiceId = "" } = useParams({ strict: false });
	const { data: invoice } = useQuery(invoiceQuery(invoiceId));
	return invoice && (invoice.number ?? "Draft");
}
