import { useQuery } from "@tanstack/react-query";
import { ApiError } from "#/api/ApiError";
import type { OrderResponse } from "#/api/generated/models";
import { AddressText } from "#/components/AddressText";
import { DataState } from "#/components/DataState";
import { DateTimeText } from "#/components/DateTimeText";
import { DetailRow } from "#/components/DetailRow";
import { ExchangeRateText } from "#/components/ExchangeRateText";
import { NotFoundPage } from "#/components/NotFoundPage";
import { OrderStatusMark } from "#/components/OrderStatusMark";
import { Page } from "#/components/Page";
import { Section } from "#/components/Section";
import { useCan } from "#/features/auth/authQueries";
import { CustomerName } from "#/features/customers/CustomerName";
import { CreatedNotice } from "#/features/orders/CreatedNotice";
import { OrderActions } from "#/features/orders/OrderActions";
import { OrderInvoice } from "#/features/orders/OrderInvoice";
import { OrderLines } from "#/features/orders/OrderLines";
import { orderQuery } from "#/features/orders/orderQueries";

/** On a wide screen longer rows would only be harder to read. */
const COLUMNS = "grid items-start gap-8 lg:grid-cols-[minmax(0,1fr)_21rem]";

export function OrderPage({ id }: { id: string }) {
	const order = useQuery(orderQuery(id));
	const canManage = useCan("orders.manage");
	if (order.error instanceof ApiError && order.error.status === 404) {
		return <NotFoundPage />;
	}
	return (
		<Page
			title={order.data?.number ?? "Order"}
			beside={order.data && <OrderStatusMark status={order.data.status} />}
		>
			<CreatedNotice id={id} />
			<DataState query={order}>
				{(current) => (
					<div className="grid max-w-268 gap-8">
						<div className={canManage || current.status !== "cancelled" ? COLUMNS : undefined}>
							<OrderDetails order={current} />
							<div className="grid min-w-0 gap-8">
								{canManage && (
									<OrderActions
										order={current}
										loading={order.isFetching}
										onRead={() => order.refetch()}
									/>
								)}
								{current.status !== "cancelled" && (
									<OrderInvoice order={current} onRead={() => order.refetch()} />
								)}
							</div>
						</div>
						<OrderLines lines={current.lines} netTotal={current.netTotal} />
					</div>
				)}
			</DataState>
		</Page>
	);
}

function OrderDetails({ order }: { order: OrderResponse }) {
	const moves = [
		["Shipped", order.shippedAt],
		["Delivered", order.deliveredAt],
		["Cancelled", order.cancelledAt],
	] as const;
	return (
		<Section title="Details">
			<dl className="grid gap-2">
				<DetailRow name="Customer">
					<CustomerName id={order.customerId}>{order.customerName}</CustomerName>
				</DetailRow>
				<DetailRow name={order.pickup ? "Pickup at" : "Delivery to"}>
					<AddressText value={order.deliveryAddress} />
				</DetailRow>
				<DetailRow name="Created">
					<DateTimeText value={order.createdAt} /> by {order.createdByName}
				</DetailRow>
				{order.exchangeRate && (
					<DetailRow name="Exchange rate">
						<ExchangeRateText value={order.exchangeRate} />
					</DetailRow>
				)}
				{moves.map(
					([name, time]) =>
						time && (
							<DetailRow key={name} name={name}>
								<DateTimeText value={time} />
							</DetailRow>
						),
				)}
			</dl>
		</Section>
	);
}
