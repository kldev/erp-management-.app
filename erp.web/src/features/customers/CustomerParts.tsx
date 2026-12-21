import { useState } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { AddressText } from "#/components/AddressText";
import { Section } from "#/components/Section";
import { ChangeAddressDialog } from "#/features/customers/ChangeAddressDialog";
import { ChangeContactDialog } from "#/features/customers/ChangeContactDialog";
import type { CustomerPartProps } from "#/features/customers/CustomerPage";
import {
	useChangeCustomerEmail,
	useChangeCustomerPhone,
} from "#/features/customers/customerQueries";
import { CUSTOMER_PART_NAMES } from "#/texts/customers";

/** What every window of a change gets. */
export type ChangeProps = Props & { onOpen: () => void };

type Props = Omit<CustomerPartProps, "onStale"> & {
	/** Reads the customer after somebody else has changed it. */
	onRead: () => Promise<CustomerResponse | undefined>;
};

/** Each part has its own button, window and operation, so nothing else is sent. */
export function CustomerParts({ customer, busy, onSaved, onRead }: Props) {
	const [changed, setChanged] = useState<Part>();
	const email = useChangeCustomerEmail(customer.id);
	const phone = useChangeCustomerPhone(customer.id);

	const window = (part: Part) => ({
		customer,
		busy,
		onRead,
		onOpen: () => setChanged(undefined),
		onSaved: (change: Partial<CustomerResponse>, version: number) => {
			// The same text again leaves the version as it was.
			setChanged(version > customer.version ? part : undefined);
			onSaved(change, version);
		},
	});

	return (
		<Section title="Address and contact">
			<dl className="divide-y border-b">
				<div className={ROW}>
					<dt className="text-muted-foreground">Address</dt>
					<dd className={VALUE}>
						<div className="min-w-0 wrap-anywhere">
							<AddressText value={customer.address} />
						</div>
						<ChangeAddressDialog {...window("address")} />
					</dd>
				</div>
				<div className={ROW}>
					<dt className="text-muted-foreground">E-mail</dt>
					<dd className={VALUE}>
						<span className="min-w-0 wrap-anywhere">{customer.email || "–"}</span>
						<ChangeContactDialog
							{...window("email")}
							part="email"
							change={email}
							onSave={(text, version) => email.mutateAsync({ email: text, version })}
						/>
					</dd>
				</div>
				<div className={ROW}>
					<dt className="text-muted-foreground">Phone</dt>
					<dd className={VALUE}>
						<span className="min-w-0 wrap-anywhere">{customer.phone || "–"}</span>
						<ChangeContactDialog
							{...window("phone")}
							part="phone"
							change={phone}
							onSave={(text, version) => phone.mutateAsync({ phone: text, version })}
						/>
					</dd>
				</div>
			</dl>
			<p role="status" className="font-medium text-delivered empty:hidden">
				{changed && `The ${CUSTOMER_PART_NAMES[changed]} has been changed.`}
			</p>
		</Section>
	);
}

type Part = keyof typeof CUSTOMER_PART_NAMES;

const ROW = "grid gap-x-2 py-2 sm:grid-cols-[9rem_1fr] sm:items-center";
/** On a phone the button is below the text. */
const VALUE = "grid min-w-0 justify-items-start gap-2 sm:flex sm:items-center sm:justify-between";
