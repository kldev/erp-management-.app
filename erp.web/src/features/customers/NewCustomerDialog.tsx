import { Plus } from "lucide-react";
import { useRef } from "react";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { Button } from "#/components/ui/button";
import {
	CustomerAddressFields,
	CustomerDetailsFields,
	CustomerEmailField,
	CustomerPhoneField,
	placeCustomerErrors,
	useCustomerForm,
} from "#/features/customers/CustomerForm";
import { useCreateCustomer } from "#/features/customers/customerQueries";
import type { CustomerValues } from "#/features/customers/schemas";

const EMPTY: CustomerValues = {
	kind: "company",
	name: "",
	taxNumber: { country: "PL", number: "" },
	address: { street: "", postalCode: "", city: "", country: "PL" },
	email: "",
	phone: "",
};

export type NewCustomer = { id: string; name: string };

type Props = { onOpen: () => void; onCreated: (customer: NewCustomer) => void };

export function NewCustomerDialog({ onOpen, onCreated }: Props) {
	const create = useCreateCustomer();
	return (
		<FormDialog
			trigger={
				<Button>
					<Plus aria-hidden />
					New customer
				</Button>
			}
			title="New customer"
			discardTitle="Discard the new customer?"
			onOpen={() => {
				create.reset();
				onOpen();
			}}
		>
			{(close) => (
				<NewCustomerForm
					create={create}
					onCreated={(customer) => {
						close();
						onCreated(customer);
					}}
				/>
			)}
		</FormDialog>
	);
}

type FormProps = {
	create: ReturnType<typeof useCreateCustomer>;
	onCreated: (customer: NewCustomer) => void;
};

function NewCustomerForm({ create, onCreated }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const refused = placeCustomerErrors(create.error);
	const form = useCustomerForm(element, EMPTY, async (customer) => {
		const { id } = await create.mutateAsync(customer);
		onCreated({ id, name: customer.name });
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
				<CustomerDetailsFields form={form} refused={refused.texts} />
				<CustomerAddressFields form={form} refused={refused.texts} />
				<CustomerEmailField form={form} refused={refused.texts} />
				<CustomerPhoneField form={form} refused={refused.texts} />
			</DialogBody>
			{/* The mutation starts only after the validation, too late for a double click. */}
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Create customer" />}
			</form.Subscribe>
		</form>
	);
}
