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
import { Movements } from "#/features/inventory/Movements";
import { StockSection } from "#/features/inventory/StockSection";

type Props = {
	id: string;
	/** The page of movements. */
	page: number | undefined;
	onPage: (page: number | undefined) => void;
};

/** On a wide screen longer fields would only be harder to read. */
const COLUMNS = "grid items-start gap-8 lg:grid-cols-[minmax(0,1fr)_21rem]";

export function ProductPage({ id, page, onPage }: Props) {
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
				{(current) => (
					<div className="grid max-w-268 gap-8">
						{canManage ? (
							<ProductCard
								current={current}
								loading={product.isFetching}
								onLoad={async () => {
									const { data, isError } = await product.refetch();
									return isError ? undefined : data;
								}}
							/>
						) : (
							<div className={COLUMNS}>
								<ProductDetails product={current} />
								<StockSection product={current} />
							</div>
						)}
						<Movements productId={id} page={page} onPage={onPage} />
					</div>
				)}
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
		<div className="grid gap-4">
			{stale && <StaleNotice typed={typed} loading={loading} onLoad={load} />}
			<div className={COLUMNS}>
				<ProductDetailsForm key={loads} {...part} onTyping={setTyped} />
				<div className="grid gap-8">
					{/* The newest stock, not the one seen at first: nobody sends it back with a change. */}
					<StockSection product={current} />
					<ProductStatus {...part} />
				</div>
			</div>
		</div>
	);
}
