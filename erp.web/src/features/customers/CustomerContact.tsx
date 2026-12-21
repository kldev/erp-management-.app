import { useState } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { Section } from "#/components/Section";
import { ChangeContactDialog } from "#/features/customers/ChangeContactDialog";
import type { ContactPart } from "#/features/customers/CustomerForm";
import type { CustomerPartProps } from "#/features/customers/CustomerPage";
import {
	useChangeCustomerEmail,
	useChangeCustomerPhone,
} from "#/features/customers/customerQueries";
import { CONTACT_NAMES } from "#/texts/customers";

type Props = Omit<CustomerPartProps, "onStale"> & {
	onRead: () => Promise<CustomerResponse | undefined>;
};

/** Each text has its own button, window and operation, so nothing else is sent. */
export function CustomerContact({ customer, busy, onSaved, onRead }: Props) {
	const [changed, setChanged] = useState<ContactPart>();
	const email = useChangeCustomerEmail(customer.id);
	const phone = useChangeCustomerPhone(customer.id);

	const window = (part: ContactPart) => ({
		part,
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
		<Section title="Contact">
			<dl className="divide-y border-b">
				<div className={ROW}>
					<dt className="text-muted-foreground">E-mail</dt>
					<dd className={VALUE}>
						<span className="min-w-0 wrap-anywhere">{customer.email || "–"}</span>
						<ChangeContactDialog
							{...window("email")}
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
							change={phone}
							onSave={(text, version) => phone.mutateAsync({ phone: text, version })}
						/>
					</dd>
				</div>
			</dl>
			<p role="status" className="font-medium text-delivered empty:hidden">
				{changed && `The ${CONTACT_NAMES[changed]} has been changed.`}
			</p>
		</Section>
	);
}

const ROW = "grid gap-x-2 py-2 sm:grid-cols-[9rem_1fr] sm:items-center";
/** On a phone the button is below the text. */
const VALUE = "grid min-w-0 justify-items-start gap-2 sm:flex sm:items-center sm:justify-between";
