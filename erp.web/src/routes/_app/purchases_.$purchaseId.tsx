import { useQuery } from "@tanstack/react-query";
import { createFileRoute, notFound, useParams } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { PurchasePage } from "#/features/purchases/PurchasePage";
import { purchaseQuery } from "#/features/purchases/purchaseQueries";
import { purchaseIdSchema } from "#/features/purchases/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/purchases_/$purchaseId")({
	staticData: {
		title: "Purchase",
		group: "Purchasing",
		parent: { title: "Purchases", to: "/purchases" },
		permission: "purchases.read",
		useName: usePurchaseNumber,
	},
	beforeLoad: ({ params }) => {
		if (!purchaseIdSchema.safeParse(params.purchaseId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params }) =>
		loadPage(queryClient, "purchases.read", () =>
			queryClient.query(purchaseQuery(params.purchaseId)),
		),
	notFoundComponent: NotFoundPage,
	component: PurchaseRoute,
});

function PurchaseRoute() {
	const { purchaseId } = Route.useParams();
	// Another purchase starts without the messages of this one.
	return <PurchasePage key={purchaseId} id={purchaseId} />;
}

function usePurchaseNumber(): string | undefined {
	const { purchaseId = "" } = useParams({ strict: false });
	return useQuery(purchaseQuery(purchaseId)).data?.number;
}
