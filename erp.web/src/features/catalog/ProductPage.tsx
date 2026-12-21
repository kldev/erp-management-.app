import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { ProductResponse } from "#/api/generated/models";
import { useSeen } from "#/api/useSeen";
import { ActiveMark } from "#/components/ActiveMark";
import { DataState } from "#/components/DataState";
import { NotFoundPage } from "#/components/NotFoundPage";
import { Page } from "#/components/Page";
import { StaleNotice } from "#/components/StaleNotice";
import { useCan } from "#/features/auth/authQueries";
import { productQuery, useIsChangingProduct } from "#/features/catalog/catalogQueries";
import { ProductDetails } from "#/features/catalog/ProductDetails";
import { ProductDetailsForm } from "#/features/catalog/ProductDetailsForm";
import { ProductStatus } from "#/features/catalog/ProductStatus";

export function ProductPage({ id }: { id: string }) {
	const product = useQuery(productQuery(id));
	const canManage = useCan("catalog.manage");
	if (product.error instanceof ApiError && product.error.status === 404) {
		return <NotFoundPage />;
	}
	return (
		<Page
			title={product.data?.name ?? "Product"}
			beside={product.data && <ActiveMark active={product.data.active} />}
		>
			<DataState query={product}>
				{(current) =>
					canManage ? (
						<ProductCard
							current={current}
							loading={product.isFetching}
							onLoad={async () => {
								const { data, isError } = await product.refetch();
								return isError ? undefined : data;
							}}
						/>
					) : (
						<ProductDetails product={current} />
					)
				}
			</DataState>
		</Page>
	);
}

type CardProps = {
	/** The newest known data. */
	current: ProductResponse;
	loading: boolean;
	onLoad: () => Promise<ProductResponse | undefined>;
};

/** What both parts of the card get. */
export type ProductPartProps = {
	/** The data the person has seen. The version goes back with the change. */
	product: ProductResponse;
	/** The other part is saving. */
	busy: boolean;
	onSaved: (change: Partial<ProductResponse>, version: number) => void;
	onStale: () => void;
};

/** The details and the status save on their own, but share one version. */
function ProductCard({ current, loading, onLoad }: CardProps) {
	const [typed, setTyped] = useState(false);
	const { seen, stale, loads, load, onSaved, onStale } = useSeen({ current, typed, onLoad });
	const busy = useIsChangingProduct(current.id);
	const part: ProductPartProps = { product: seen, busy, onSaved, onStale };
	return (
		// On a wide screen longer fields would only be harder to read.
		<div className="grid max-w-268 gap-4">
			{stale && <StaleNotice typed={typed} loading={loading} onLoad={load} />}
			<div className="grid items-start gap-x-8 gap-y-8 lg:grid-cols-[minmax(0,1fr)_21rem]">
				<ProductDetailsForm key={loads} {...part} onTyping={setTyped} />
				<ProductStatus {...part} />
			</div>
		</div>
	);
}
