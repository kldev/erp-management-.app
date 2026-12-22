import { createFileRoute, notFound } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { EditPurchasePage } from "#/features/purchases/EditPurchasePage";
import { purchaseQuery } from "#/features/purchases/purchaseQueries";
import { purchaseIdSchema } from "#/features/purchases/schemas";
import { loadPage } from "#/features/shell/loadPage";
import { supplierQuery } from "#/features/suppliers/supplierQueries";

export const Route = createFileRoute("/_app/purchases_/$purchaseId_/edit")({
	staticData: {
		title: "Edit draft",
		group: "Purchasing",
		parent: { title: "Purchases", to: "/purchases" },
		permission: "purchases.manage",
	},
	beforeLoad: ({ params }) => {
		if (!purchaseIdSchema.safeParse(params.purchaseId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params }) =>
		loadPage(queryClient, "purchases.manage", async () => {
			const { supplierId } = await queryClient.query(purchaseQuery(params.purchaseId));
			await queryClient.query(supplierQuery(supplierId));
		}),
	notFoundComponent: NotFoundPage,
	component: EditPurchaseRoute,
});

function EditPurchaseRoute() {
	const { purchaseId } = Route.useParams();
	return <EditPurchasePage key={purchaseId} id={purchaseId} />;
}
