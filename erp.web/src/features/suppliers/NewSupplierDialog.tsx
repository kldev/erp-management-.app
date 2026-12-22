import { Plus } from "lucide-react";
import { useRef } from "react";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { Button } from "#/components/ui/button";
import {
	placeSupplierErrors,
	SupplierAddressFields,
	SupplierDetailsFields,
	SupplierEmailField,
	SupplierPhoneField,
	useSupplierForm,
} from "#/features/suppliers/SupplierForm";
import type { SupplierValues } from "#/features/suppliers/schemas";
import { useCreateSupplier } from "#/features/suppliers/supplierQueries";

const EMPTY: SupplierValues = {
	name: "",
	taxNumber: { country: "PL", number: "" },
	address: { street: "", postalCode: "", city: "", country: "PL" },
	email: "",
	phone: "",
};

export type NewSupplier = { id: string; name: string };

type Props = { onOpen: () => void; onCreated: (supplier: NewSupplier) => void };

export function NewSupplierDialog({ onOpen, onCreated }: Props) {
	const create = useCreateSupplier();
	return (
		<FormDialog
			trigger={
				<Button>
					<Plus aria-hidden />
					New supplier
				</Button>
			}
			title="New supplier"
			discardTitle="Discard the new supplier?"
			onOpen={() => {
				create.reset();
				onOpen();
			}}
		>
			{(close) => (
				<NewSupplierForm
					create={create}
					onCreated={(supplier) => {
						close();
						onCreated(supplier);
					}}
				/>
			)}
		</FormDialog>
	);
}

type FormProps = {
	create: ReturnType<typeof useCreateSupplier>;
	onCreated: (supplier: NewSupplier) => void;
};

function NewSupplierForm({ create, onCreated }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const refused = placeSupplierErrors(create.error);
	const form = useSupplierForm(element, EMPTY, async (supplier) => {
		const { id } = await create.mutateAsync(supplier);
		onCreated({ id, name: supplier.name });
	});

	return (
		<form
			ref={element}
			noValidate
			className="flex min-h-0 flex-col"
			onSubmit={(event) => {
				event.preventDefault();
				form.handleSubmit();
			}}
		>
			<DialogBody>
				{refused.rest != null && <ErrorAlert error={refused.rest} />}
				<SupplierDetailsFields form={form} refused={refused.texts} />
				<SupplierAddressFields form={form} refused={refused.texts} />
				<SupplierEmailField form={form} refused={refused.texts} />
				<SupplierPhoneField form={form} refused={refused.texts} />
			</DialogBody>
			{/* The mutation starts only after the validation, too late for a double click. */}
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Create supplier" />}
			</form.Subscribe>
		</form>
	);
}
