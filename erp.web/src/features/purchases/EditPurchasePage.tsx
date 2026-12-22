import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useNavigate } from "@tanstack/react-router";
import { useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { PurchaseResponse, SupplierResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { ErrorAlert } from "#/components/ErrorAlert";
import { NotFoundPage } from "#/components/NotFoundPage";
import { Page } from "#/components/Page";
import { StaleNotice } from "#/components/StaleNotice";
import { buttonVariants } from "#/components/ui/button";
import { isOutdated } from "#/features/purchases/isOutdated";
import { PurchaseForm } from "#/features/purchases/PurchaseForm";
import { purchaseQuery, useChangePurchase } from "#/features/purchases/purchaseQueries";
import { toTyped } from "#/features/purchases/typedPurchase";
import { supplierQuery } from "#/features/suppliers/supplierQueries";

export function EditPurchasePage({ id }: { id: string }) {
	const purchase = useQuery(purchaseQuery(id));
	const supplierId = purchase.data?.supplierId;
	const supplier = useQuery({ ...supplierQuery(supplierId ?? ""), enabled: !!supplierId });
	if (purchase.error instanceof ApiError && purchase.error.status === 404) {
		return <NotFoundPage />;
	}
	return (
		<Page title={purchase.data ? `Edit ${purchase.data.number}` : "Edit purchase"}>
			<DataState query={purchase}>
				{(current) => (
					<DataState query={supplier}>
						{(seller) => <EditPurchase purchase={current} supplier={seller} />}
					</DataState>
				)}
			</DataState>
		</Page>
	);
}

type Opened = { purchase: PurchaseResponse; supplier: SupplierResponse };

/**
 * Keeps the purchase from the moment the page opened. Data that comes later from the background does not change it, so a
 * change of somebody else is noticed at saving and nothing typed disappears.
 */
function EditPurchase(props: Opened) {
	const queryClient = useQueryClient();
	const navigate = useNavigate();
	const [{ purchase, supplier }, setOpened] = useState<Opened>(props);
	const [loading, setLoading] = useState(false);
	const { id, version } = purchase;
	const change = useChangePurchase(id);

	if (purchase.status !== "draft") {
		return (
			<div className="grid justify-items-start gap-3">
				<p>This purchase is no longer a draft, so it cannot be edited.</p>
				<BackToPurchase id={id}>Go to the purchase</BackToPurchase>
			</div>
		);
	}

	const load = async () => {
		setLoading(true);
		try {
			const newest = await queryClient.query({ ...purchaseQuery(id), staleTime: 0 });
			const seller = await queryClient.query(supplierQuery(newest.supplierId));
			setOpened({ purchase: newest, supplier: seller });
		} catch {
			// The notice stays, with its button. A deleted purchase is not found by the page itself.
		}
		setLoading(false);
	};

	return (
		<PurchaseForm
			// Loaded data replaces everything typed.
			key={version}
			initial={toTyped(purchase, supplier)}
			submit="Save"
			discardTitle="Discard your changes?"
			onSave={async (typed) => {
				await change.mutateAsync({ ...typed, version });
				return () => navigate({ to: "/purchases/$purchaseId", params: { purchaseId: id } });
			}}
			explain={(error) =>
				isOutdated(error) ? (
					<StaleNotice typed loading={loading} onLoad={load} />
				) : (
					<ErrorAlert error={error} />
				)
			}
		>
			<BackToPurchase id={id}>Cancel</BackToPurchase>
		</PurchaseForm>
	);
}

function BackToPurchase({ id, children }: { id: string; children: string }) {
	return (
		<Link
			to="/purchases/$purchaseId"
			params={{ purchaseId: id }}
			className={buttonVariants({ variant: "outline" })}
		>
			{children}
		</Link>
	);
}
