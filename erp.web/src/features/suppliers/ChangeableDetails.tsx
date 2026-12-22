import { useState } from "react";
import type { SupplierResponse } from "#/api/generated/models";
import { ChangeSupplierDialog } from "#/features/suppliers/ChangeSupplierDialog";
import { SupplierDetails } from "#/features/suppliers/SupplierDetails";
import {
	SupplierAddressFields,
	SupplierDetailsFields,
	SupplierEmailField,
	SupplierPhoneField,
} from "#/features/suppliers/SupplierForm";
import {
	useChangeSupplierAddress,
	useChangeSupplierDetails,
	useChangeSupplierEmail,
	useChangeSupplierPhone,
} from "#/features/suppliers/supplierQueries";
import { SUPPLIER_PART_CHANGED, type SupplierPart } from "#/texts/suppliers";

type Props = {
	supplier: SupplierResponse;
	/** The status is being saved. */
	busy: boolean;
	/** Reads the supplier after somebody else has changed it. */
	onRead: () => Promise<SupplierResponse | undefined>;
};

/** Each part has its own button, window and operation, so nothing else is sent. */
export function ChangeableDetails({ supplier, busy, onRead }: Props) {
	const { id } = supplier;
	const [changed, setChanged] = useState<SupplierPart>();
	const details = useChangeSupplierDetails(id);
	const address = useChangeSupplierAddress(id);
	const email = useChangeSupplierEmail(id);
	const phone = useChangeSupplierPhone(id);

	const window = (part: SupplierPart) => ({
		part,
		supplier,
		busy,
		onRead,
		onOpen: () => setChanged(undefined),
		onSaved: () => setChanged(part),
	});

	return (
		<SupplierDetails
			supplier={supplier}
			actions={{
				details: (
					<ChangeSupplierDialog
						{...window("details")}
						Fields={SupplierDetailsFields}
						change={details}
						onSave={({ name, taxNumber }, version) =>
							details.mutateAsync({ name, taxNumber, version })
						}
					/>
				),
				address: (
					<ChangeSupplierDialog
						{...window("address")}
						Fields={SupplierAddressFields}
						change={address}
						onSave={(typed, version) => address.mutateAsync({ address: typed.address, version })}
					/>
				),
				email: (
					<ChangeSupplierDialog
						{...window("email")}
						Fields={SupplierEmailField}
						change={email}
						onSave={(typed, version) => email.mutateAsync({ email: typed.email, version })}
					/>
				),
				phone: (
					<ChangeSupplierDialog
						{...window("phone")}
						Fields={SupplierPhoneField}
						change={phone}
						onSave={(typed, version) => phone.mutateAsync({ phone: typed.phone, version })}
					/>
				),
			}}
		>
			<p role="status" className="font-medium text-delivered empty:hidden">
				{changed && SUPPLIER_PART_CHANGED[changed]}
			</p>
		</SupplierDetails>
	);
}
