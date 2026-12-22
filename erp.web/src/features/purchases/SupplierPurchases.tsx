import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { cn } from "cn";
import { Plus } from "lucide-react";
import type { SupplierResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { Section } from "#/components/Section";
import { buttonVariants } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { PurchaseRows } from "#/features/purchases/PurchaseRows";
import { latestPurchasesQuery } from "#/features/purchases/purchaseQueries";

/** The newest purchases on the page of a supplier. */
export function SupplierPurchases({ supplier }: { supplier: SupplierResponse }) {
	const purchases = useQuery(latestPurchasesQuery(supplier.id));
	const canManage = useCan("purchases.manage");
	const search = { supplierId: supplier.id };
	return (
		<Section title="Latest purchases">
			<DataState
				query={purchases}
				isEmpty={({ items }) => items.length === 0}
				empty="Nothing has been bought from this supplier yet."
			>
				{({ items }) => (
					<div>
						<PurchaseRows purchases={items} ofOne />
						<Link
							to="/purchases"
							search={search}
							className="mt-2.5 inline-block font-semibold text-primary hover:underline"
						>
							All purchases from this supplier
						</Link>
					</div>
				)}
			</DataState>
			{canManage && supplier.active && (
				<Link
					to="/purchases/new"
					search={search}
					className={cn(buttonVariants({ variant: "outline" }), "justify-self-start")}
				>
					<Plus aria-hidden />
					New purchase
				</Link>
			)}
		</Section>
	);
}
