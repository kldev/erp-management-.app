import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { CustomerResponse } from "#/api/generated/models";
import { useSeen } from "#/api/useSeen";
import { ActiveMark } from "#/components/ActiveMark";
import { DataState } from "#/components/DataState";
import { NotFoundPage } from "#/components/NotFoundPage";
import { Page } from "#/components/Page";
import { StaleNotice } from "#/components/StaleNotice";
import { useCan } from "#/features/auth/authQueries";
import { CustomerContact } from "#/features/customers/CustomerContact";
import { CustomerDetails } from "#/features/customers/CustomerDetails";
import { CustomerDetailsForm } from "#/features/customers/CustomerDetailsForm";
import { CustomerStatus } from "#/features/customers/CustomerStatus";
import { customerQuery, useIsChangingCustomer } from "#/features/customers/customerQueries";

/** On a wide screen longer fields would only be harder to read. */
const COLUMNS = "grid items-start gap-8 lg:grid-cols-[minmax(0,1fr)_21rem]";

export function CustomerPage({ id }: { id: string }) {
	const customer = useQuery(customerQuery(id));
	const canManage = useCan("customers.manage");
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
					<div className="max-w-268">
						{canManage ? (
							<CustomerCard
								current={current}
								loading={customer.isFetching}
								onLoad={async () => {
									const { data, isError } = await customer.refetch();
									return isError ? undefined : data;
								}}
							/>
						) : (
							<CustomerDetails customer={current} />
						)}
					</div>
				)}
			</DataState>
		</Page>
	);
}

type CardProps = {
	/** The newest known data. */
	current: CustomerResponse;
	loading: boolean;
	onLoad: () => Promise<CustomerResponse | undefined>;
};

/** What the parts of the card get. */
export type CustomerPartProps = {
	/** The data the person has seen. The version goes back with the change. */
	customer: CustomerResponse;
	/** Another part is saving. */
	busy: boolean;
	onSaved: (change: Partial<CustomerResponse>, version: number) => void;
	onStale: () => void;
};

/** The details, the contact and the status save on their own, but share one version. */
function CustomerCard({ current, loading, onLoad }: CardProps) {
	const [typed, setTyped] = useState(false);
	const { seen, stale, loads, load, onSaved, onStale } = useSeen({ current, typed, onLoad });
	const busy = useIsChangingCustomer(current.id);
	const part: CustomerPartProps = { customer: seen, busy, onSaved, onStale };
	return (
		<div className="grid gap-4">
			{stale && <StaleNotice typed={typed} loading={loading} onLoad={load} />}
			<div className={COLUMNS}>
				<div className="grid gap-8">
					<CustomerDetailsForm key={loads} {...part} onTyping={setTyped} />
					<CustomerContact customer={seen} busy={busy} onSaved={onSaved} onRead={onLoad} />
				</div>
				<CustomerStatus {...part} />
			</div>
		</div>
	);
}
