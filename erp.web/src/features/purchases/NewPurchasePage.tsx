import { useQuery } from "@tanstack/react-query";
import { Link, useNavigate } from "@tanstack/react-router";
import { useState } from "react";
import { ApiError } from "#/api/ApiError";
import { Currency, type SupplierResponse } from "#/api/generated/models";
import { newRequestKey } from "#/api/requestKey";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Page } from "#/components/Page";
import { Skeleton } from "#/components/ui/skeleton";
import { PurchaseForm } from "#/features/purchases/PurchaseForm";
import { useCreatePurchase } from "#/features/purchases/purchaseQueries";
import type { TypedPurchase } from "#/features/purchases/typedPurchase";
import { supplierQuery } from "#/features/suppliers/supplierQueries";

/** The supplier may come from the address. Without an active one the person chooses. */
export function NewPurchasePage({ supplierId }: { supplierId: string | undefined }) {
	const supplier = useQuery({ ...supplierQuery(supplierId ?? ""), enabled: !!supplierId });
	return (
		<Page title="New purchase">
			{supplier.isLoading ? (
				<div role="status" className="grid max-w-268 gap-2">
					<span className="sr-only">Loading</span>
					<Skeleton className="h-8" />
					<Skeleton className="h-8" />
				</div>
			) : (
				<NewPurchaseForm given={supplier.data?.active ? supplier.data : null} />
			)}
		</Page>
	);
}

function NewPurchaseForm({ given }: { given: SupplierResponse | null }) {
	const navigate = useNavigate();
	const create = useCreatePurchase();
	/** One for the whole form, so a purchase sent twice is still one purchase. */
	const [key] = useState(newRequestKey);
	const [initial] = useState<TypedPurchase>({ supplier: given, currency: Currency.PLN, lines: [] });
	return (
		<PurchaseForm
			initial={initial}
			submit="Create draft"
			discardTitle="Discard this purchase?"
			onSave={async (purchase) => {
				const { id } = await create.mutateAsync({ key, purchase });
				// The way back leads to the list and not to an empty form.
				return () =>
					navigate({ to: "/purchases/$purchaseId", params: { purchaseId: id }, replace: true });
			}}
			explain={(error) => (
				<ErrorAlert error={error}>
					{error instanceof ApiError && error.code === "purchase_order.key_already_used" && (
						<Link to="/purchases">Go to purchases</Link>
					)}
				</ErrorAlert>
			)}
		/>
	);
}
