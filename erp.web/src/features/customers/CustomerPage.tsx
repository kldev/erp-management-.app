import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { CustomerResponse } from "#/api/generated/models";
import { ActiveMark } from "#/components/ActiveMark";
import { DataState } from "#/components/DataState";
import { NotFoundPage } from "#/components/NotFoundPage";
import { Page } from "#/components/Page";
import { StaleNotice } from "#/components/StaleNotice";
import { useCan } from "#/features/auth/authQueries";
import { ChangeableDetails } from "#/features/customers/ChangeableDetails";
import { CustomerDetails } from "#/features/customers/CustomerDetails";
import { CustomerStatus } from "#/features/customers/CustomerStatus";
import { customerQuery, useIsChangingCustomer } from "#/features/customers/customerQueries";
import { CustomerInvoices } from "#/features/invoices/CustomerInvoices";
import { CustomerOrders } from "#/features/orders/CustomerOrders";

/** On a wide screen longer fields would only be harder to read. */
const COLUMNS = "grid items-start gap-8 lg:grid-cols-[minmax(0,1fr)_21rem]";

export function CustomerPage({ id }: { id: string }) {
	const customer = useQuery(customerQuery(id));
	const canManage = useCan("customers.manage");
	const canSeeOrders = useCan("orders.read");
	const canSeeInvoices = useCan("invoices.read");
	if (customer.error instanceof ApiError && customer.error.status === 404) {
		return <NotFoundPage />;
	}
	return (
		<Page
			title={customer.data?.name ?? "Customer"}
			beside={customer.data && <ActiveMark active={customer.data.active} />}
		>
			<DataState query={customer}>
				{(current) => (
					<div className="grid max-w-268 gap-8">
						{canManage ? (
							<CustomerCard
								customer={current}
								loading={customer.isFetching}
								onRead={async () => {
									const { data, isError } = await customer.refetch();
									return isError ? undefined : data;
								}}
							/>
						) : (
							<div className="max-w-160">
								<CustomerDetails customer={current} />
							</div>
						)}
						{canSeeOrders && <CustomerOrders customer={current} />}
						{canSeeInvoices && <CustomerInvoices customer={current} />}
					</div>
				)}
			</DataState>
		</Page>
	);
}

type CardProps = {
	customer: CustomerResponse;
	loading: boolean;
	onRead: () => Promise<CustomerResponse | undefined>;
};

/** Each part changes on its own, but all of them share one version. */
function CustomerCard({ customer, loading, onRead }: CardProps) {
	/** The version with which a change of the status was refused. Newer data takes the notice away. */
	const [refused, setRefused] = useState<number>();
	const busy = useIsChangingCustomer(customer.id);
	return (
		<div className="grid gap-4">
			{refused === customer.version && (
				<StaleNotice typed={false} loading={loading} onLoad={onRead} />
			)}
			<div className={COLUMNS}>
				<ChangeableDetails customer={customer} busy={busy} onRead={onRead} />
				<CustomerStatus
					customer={customer}
					busy={busy}
					onStale={() => setRefused(customer.version)}
				/>
			</div>
		</div>
	);
}
