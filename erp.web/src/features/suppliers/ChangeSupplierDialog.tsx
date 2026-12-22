import { Pencil } from "lucide-react";
import { type ComponentType, useRef } from "react";
import type {
	CreateSupplierRequest,
	SupplierResponse,
	VersionResponse,
} from "#/api/generated/models";
import { isStale } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { StaleNotice } from "#/components/StaleNotice";
import { Button } from "#/components/ui/button";
import { useOpened } from "#/components/useOpened";
import {
	placeSupplierErrors,
	type SupplierFieldsProps,
	useSupplierForm,
} from "#/features/suppliers/SupplierForm";
import type { SupplierValues } from "#/features/suppliers/schemas";
import { SUPPLIER_PART_NAMES, type SupplierPart } from "#/texts/suppliers";

type Props = {
	part: SupplierPart;
	/** The data on the page. */
	supplier: SupplierResponse;
	/** Another change of this supplier is being saved. */
	busy: boolean;
	/** The fields of this part. */
	Fields: ComponentType<SupplierFieldsProps>;
	/** The mutation behind the form. */
	change: { error: unknown; reset: () => void };
	onOpen: () => void;
	/** Sends only this part. */
	onSave: (typed: CreateSupplierRequest, version: number) => Promise<VersionResponse>;
	/** Not called when nothing was different. */
	onSaved: () => void;
	onRead: () => Promise<SupplierResponse | undefined>;
};

/** The button and the window of one part of a supplier. */
export function ChangeSupplierDialog({ busy, onOpen, ...props }: Props) {
	const name = SUPPLIER_PART_NAMES[props.part];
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
			{(close) => <ChangeSupplierForm {...props} onClose={close} />}
		</FormDialog>
	);
}

type FormProps = Omit<Props, "part" | "busy" | "onOpen"> & { onClose: () => void };

/** The form knows the whole supplier, as in the window of a new one, but shows and sends one part. */
function ChangeSupplierForm({ supplier, Fields, change, onRead, ...props }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const { opened, stale, loading, load, onStale } = useOpened(supplier, onRead);
	const refused = placeSupplierErrors(change.error);

	const form = useSupplierForm(element, toValues(opened), async (typed) => {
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

/** Without the identifier, the version and the status, which are not typed. */
function toValues({ name, taxNumber, address, email, phone }: SupplierResponse): SupplierValues {
	return { name, taxNumber, address, email, phone };
}
