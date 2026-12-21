import { Plus } from "lucide-react";
import { useRef } from "react";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { Button } from "#/components/ui/button";
import {
	CustomerFields,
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

type Props = {
	onOpen: () => void;
	/** Gets the name of the new customer. */
	onCreated: (name: string) => void;
};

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
					onCreated={(name) => {
						close();
						onCreated(name);
					}}
				/>
			)}
		</FormDialog>
	);
}

type FormProps = {
	create: ReturnType<typeof useCreateCustomer>;
	onCreated: (name: string) => void;
};

function NewCustomerForm({ create, onCreated }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const refused = placeCustomerErrors(create.error);
	const form = useCustomerForm(element, EMPTY, async (customer) => {
		await create.mutateAsync(customer);
		onCreated(customer.name);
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
				<CustomerFields form={form} refused={refused.texts} />
			</DialogBody>
			{/* The mutation starts only after the validation, too late for a double click. */}
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Create customer" />}
			</form.Subscribe>
		</form>
	);
}
