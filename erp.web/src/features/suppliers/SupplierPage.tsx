import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { SupplierResponse } from "#/api/generated/models";
import { ActiveMark } from "#/components/ActiveMark";
import { DataState } from "#/components/DataState";
import { NotFoundPage } from "#/components/NotFoundPage";
import { Page } from "#/components/Page";
import { StaleNotice } from "#/components/StaleNotice";
import { useCan } from "#/features/auth/authQueries";
import { SupplierPurchases } from "#/features/purchases/SupplierPurchases";
import { ChangeableDetails } from "#/features/suppliers/ChangeableDetails";
import { SupplierStatus } from "#/features/suppliers/SupplierStatus";
import { supplierQuery, useIsChangingSupplier } from "#/features/suppliers/supplierQueries";

/** On a wide screen longer fields would only be harder to read. */
const COLUMNS = "grid items-start gap-8 lg:grid-cols-[minmax(0,1fr)_21rem]";

export function SupplierPage({ id }: { id: string }) {
	const supplier = useQuery(supplierQuery(id));
	const canSeePurchases = useCan("purchases.read");
	if (supplier.error instanceof ApiError && supplier.error.status === 404) {
		return <NotFoundPage />;
	}
	return (
		<Page
			title={supplier.data?.name ?? "Supplier"}
			beside={supplier.data && <ActiveMark active={supplier.data.active} />}
		>
			<DataState query={supplier}>
				{(current) => (
					<div className="grid max-w-268 gap-8">
						<SupplierCard
							supplier={current}
							loading={supplier.isFetching}
							onRead={async () => {
								const { data, isError } = await supplier.refetch();
								return isError ? undefined : data;
							}}
						/>
						{canSeePurchases && <SupplierPurchases supplier={current} />}
					</div>
				)}
			</DataState>
		</Page>
	);
}

type CardProps = {
	supplier: SupplierResponse;
	loading: boolean;
	onRead: () => Promise<SupplierResponse | undefined>;
};

/** Each part changes on its own, but all of them share one version. */
function SupplierCard({ supplier, loading, onRead }: CardProps) {
	/** The version with which a change of the status was refused. Newer data takes the notice away. */
	const [refused, setRefused] = useState<number>();
	const busy = useIsChangingSupplier(supplier.id);
	return (
		<div className="grid gap-4">
			{refused === supplier.version && (
				<StaleNotice typed={false} loading={loading} onLoad={onRead} />
			)}
			<div className={COLUMNS}>
				<ChangeableDetails supplier={supplier} busy={busy} onRead={onRead} />
				<SupplierStatus
					supplier={supplier}
					busy={busy}
					onStale={() => setRefused(supplier.version)}
				/>
			</div>
		</div>
	);
}
