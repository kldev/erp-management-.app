import { createFileRoute, notFound } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { customerQuery } from "#/features/customers/customerQueries";
import { EditInvoicePage } from "#/features/invoices/EditInvoicePage";
import { invoiceQuery } from "#/features/invoices/invoiceQueries";
import { invoiceIdSchema } from "#/features/invoices/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/invoices_/$invoiceId_/edit")({
	staticData: {
		title: "Edit draft",
		group: "Sales",
		parent: { title: "Invoices", to: "/invoices" },
		permission: "invoices.manage",
	},
	beforeLoad: ({ params }) => {
		if (!invoiceIdSchema.safeParse(params.invoiceId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params }) =>
		loadPage(queryClient, "invoices.manage", async () => {
			const { customerId } = await queryClient.query(invoiceQuery(params.invoiceId));
			await queryClient.query(customerQuery(customerId));
		}),
	notFoundComponent: NotFoundPage,
	component: EditInvoiceRoute,
});

function EditInvoiceRoute() {
	const { invoiceId } = Route.useParams();
	return <EditInvoicePage key={invoiceId} id={invoiceId} />;
}
