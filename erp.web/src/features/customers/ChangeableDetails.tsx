import { useState } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { ChangeCustomerDialog } from "#/features/customers/ChangeCustomerDialog";
import { ConfirmVatNumberDialog } from "#/features/customers/ConfirmVatNumberDialog";
import { CustomerDetails } from "#/features/customers/CustomerDetails";
import {
	CustomerAddressFields,
	CustomerDetailsFields,
	CustomerEmailField,
	CustomerPhoneField,
} from "#/features/customers/CustomerForm";
import {
	useChangeCustomerAddress,
	useChangeCustomerDetails,
	useChangeCustomerEmail,
	useChangeCustomerPhone,
} from "#/features/customers/customerQueries";
import { CUSTOMER_PART_CHANGED, type CustomerPart } from "#/texts/customers";

type Props = {
	customer: CustomerResponse;
	/** The status is being saved. */
	busy: boolean;
	/** Reads the customer after somebody else has changed it. */
	onRead: () => Promise<CustomerResponse | undefined>;
};

/** Each part has its own button, window and operation, so nothing else is sent. */
export function ChangeableDetails({ customer, busy, onRead }: Props) {
	const { id } = customer;
	const [changed, setChanged] = useState<CustomerPart>();
	const details = useChangeCustomerDetails(id);
	const address = useChangeCustomerAddress(id);
	const email = useChangeCustomerEmail(id);
	const phone = useChangeCustomerPhone(id);

	const window = (part: CustomerPart) => ({
		part,
		customer,
		busy,
		onRead,
		onOpen: () => setChanged(undefined),
		onSaved: () => setChanged(part),
	});

	return (
		<CustomerDetails
			customer={customer}
			confirmVatNumber={(result) => (
				<ConfirmVatNumberDialog customer={customer} busy={busy} onRead={onRead} result={result} />
			)}
			actions={{
				details: (
					<ChangeCustomerDialog
						{...window("details")}
						Fields={CustomerDetailsFields}
						change={details}
						onSave={({ kind, name, taxNumber }, version) =>
							details.mutateAsync({ kind, name, taxNumber, version })
						}
					/>
				),
				address: (
					<ChangeCustomerDialog
						{...window("address")}
						Fields={CustomerAddressFields}
						change={address}
						onSave={(typed, version) => address.mutateAsync({ address: typed.address, version })}
					/>
				),
				email: (
					<ChangeCustomerDialog
						{...window("email")}
						Fields={CustomerEmailField}
						change={email}
						onSave={(typed, version) => email.mutateAsync({ email: typed.email, version })}
					/>
				),
				phone: (
					<ChangeCustomerDialog
						{...window("phone")}
						Fields={CustomerPhoneField}
						change={phone}
						onSave={(typed, version) => phone.mutateAsync({ phone: typed.phone, version })}
					/>
				),
			}}
		>
			<p role="status" className="font-medium text-delivered empty:hidden">
				{changed && CUSTOMER_PART_CHANGED[changed]}
			</p>
		</CustomerDetails>
	);
}
