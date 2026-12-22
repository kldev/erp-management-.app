import { useQuery } from "@tanstack/react-query";
import { ApiError } from "#/api/ApiError";
import type { PurchaseMoveResponse, PurchaseResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { DateTimeText } from "#/components/DateTimeText";
import { DetailRow } from "#/components/DetailRow";
import { ExchangeRateText } from "#/components/ExchangeRateText";
import { NotFoundPage } from "#/components/NotFoundPage";
import { Page } from "#/components/Page";
import { PurchaseStatusMark } from "#/components/PurchaseStatusMark";
import { Section } from "#/components/Section";
import { PurchaseActions } from "#/features/purchases/PurchaseActions";
import { PurchaseLines } from "#/features/purchases/PurchaseLines";
import { purchaseQuery } from "#/features/purchases/purchaseQueries";
import { SupplierName } from "#/features/suppliers/SupplierName";

/** On a wide screen longer rows would only be harder to read. */
const COLUMNS = "grid items-start gap-8 lg:grid-cols-[minmax(0,1fr)_21rem]";

export function PurchasePage({ id }: { id: string }) {
	const purchase = useQuery(purchaseQuery(id));
	if (purchase.error instanceof ApiError && purchase.error.status === 404) {
		return <NotFoundPage />;
	}
	return (
		<Page
			title={purchase.data?.number ?? "Purchase"}
			beside={purchase.data && <PurchaseStatusMark status={purchase.data.status} />}
		>
			<DataState query={purchase}>
				{(current) => (
					<div className="grid max-w-268 gap-8">
						<div className={COLUMNS}>
							<PurchaseDetails purchase={current} />
							<PurchaseActions
								purchase={current}
								loading={purchase.isFetching}
								onRead={() => purchase.refetch()}
							/>
						</div>
						<PurchaseLines purchase={current} />
					</div>
				)}
			</DataState>
		</Page>
	);
}

function PurchaseDetails({ purchase }: { purchase: PurchaseResponse }) {
	const { submittedAt, exchangeRate, approval, receipt, cancelledAt } = purchase;
	return (
		<Section title="Details">
			<dl className="grid gap-2">
				<DetailRow name="Supplier">
					<SupplierName id={purchase.supplierId}>{purchase.supplierName}</SupplierName>
				</DetailRow>
				<DetailRow name="Author">{purchase.author.name}</DetailRow>
				<DetailRow name="Created">
					<DateTimeText value={purchase.createdAt} />
				</DetailRow>
				{submittedAt && (
					<DetailRow name="Submitted">
						<DateTimeText value={submittedAt} />
					</DetailRow>
				)}
				{exchangeRate && (
					<DetailRow name="Exchange rate">
						<ExchangeRateText value={exchangeRate} />
					</DetailRow>
				)}
				{approval && <MoveRow name="Approved" move={approval} />}
				{receipt && <MoveRow name="Received" move={receipt} />}
				{cancelledAt && (
					<DetailRow name="Cancelled">
						<DateTimeText value={cancelledAt} />
					</DetailRow>
				)}
			</dl>
		</Section>
	);
}

function MoveRow({ name, move }: { name: string; move: PurchaseMoveResponse }) {
	return (
		<DetailRow name={name}>
			<DateTimeText value={move.at} /> by {move.personName}
		</DetailRow>
	);
}
