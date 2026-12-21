import { Pencil } from "lucide-react";
import { type ComponentType, useRef } from "react";
import type {
	CreateCustomerRequest,
	CustomerResponse,
	VersionResponse,
} from "#/api/generated/models";
import { isStale } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { StaleNotice } from "#/components/StaleNotice";
import { Button } from "#/components/ui/button";
import {
	type CustomerFieldsProps,
	placeCustomerErrors,
	useCustomerForm,
} from "#/features/customers/CustomerForm";
import type { CustomerValues } from "#/features/customers/schemas";
import { useOpenedCustomer } from "#/features/customers/useOpenedCustomer";
import { CUSTOMER_PART_NAMES, type CustomerPart } from "#/texts/customers";

type Props = {
	part: CustomerPart;
	/** The data on the page. */
	customer: CustomerResponse;
	/** Another change of this customer is being saved. */
	busy: boolean;
	/** The fields of this part. */
	Fields: ComponentType<CustomerFieldsProps>;
	/** The mutation behind the form. */
	change: { error: unknown; reset: () => void };
	onOpen: () => void;
	/** Sends only this part. */
	onSave: (typed: CreateCustomerRequest, version: number) => Promise<VersionResponse>;
	/** Not called when nothing was different. */
	onSaved: () => void;
	onRead: () => Promise<CustomerResponse | undefined>;
};

/** The button and the window of one part of a customer. */
export function ChangeCustomerDialog({ busy, onOpen, ...props }: Props) {
	const name = CUSTOMER_PART_NAMES[props.part];
	return (
		<FormDialog
			trigger={
				<Button
					variant="outline"
					size="sm"
					className="justify-self-start"
					disabled={busy}
					focusableWhenDisabled
				>
					<Pencil aria-hidden />
					Change {name}
				</Button>
			}
			title={`Change ${name}`}
			discardTitle={`Discard the new ${name}?`}
			onOpen={() => {
				props.change.reset();
				onOpen();
			}}
		>
			{(close) => <ChangeCustomerForm {...props} onClose={close} />}
		</FormDialog>
	);
}

type FormProps = Omit<Props, "part" | "busy" | "onOpen"> & { onClose: () => void };

/** The form knows the whole customer, as in the window of a new one, but shows and sends one part. */
function ChangeCustomerForm({ customer, Fields, change, onRead, ...props }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const { opened, stale, loading, load, onStale } = useOpenedCustomer(customer, onRead);
	const refused = placeCustomerErrors(change.error);

	const form = useCustomerForm(element, toValues(opened), async (typed) => {
		try {
			const { version } = await props.onSave(typed, opened.version);
			props.onClose();
			if (version > opened.version) {
				props.onSaved();
			}
		} catch (error) {
			if (isStale(error)) {
				onStale();
			}
			throw error;
		}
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
				{stale && (
					<StaleNotice
						typed
						loading={loading}
						onLoad={async () => {
							const newest = await load();
							if (newest) {
								form.reset(toValues(newest));
								element.current?.querySelector("input")?.focus();
							}
						}}
					/>
				)}
				{refused.rest != null && !isStale(refused.rest) && <ErrorAlert error={refused.rest} />}
				<Fields form={form} refused={refused.texts} />
			</DialogBody>
			{/* The mutation starts only after the validation, too late for a double click. */}
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit="Save" />}
			</form.Subscribe>
		</form>
	);
}

function toValues(customer: CustomerResponse): CustomerValues {
	const { kind, name, taxNumber, address, email, phone } = customer;
	return {
		kind,
		name,
		// Ready for a person that turns out to be a company.
		taxNumber: taxNumber ?? { country: address.country, number: "" },
		address,
		email,
		phone,
	};
}
