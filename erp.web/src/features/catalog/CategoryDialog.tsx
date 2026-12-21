import { useForm } from "@tanstack/react-form";
import { type ReactElement, useRef, useState } from "react";
import { isStale, placeErrors } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { StaleNotice } from "#/components/StaleNotice";
import { TextField } from "#/components/TextField";
import { categorySchema } from "#/features/catalog/schemas";

const place = (error: unknown) =>
	placeErrors(error, ["name"], { places: { "category.name_taken": "name" } });

type Props = {
	trigger: ReactElement;
	title: string;
	discardTitle: string;
	submit: string;
	/** The name to start with. */
	name: string;
	/** The mutation behind the form. */
	change: { isPending: boolean; error: unknown; reset: () => void };
	onOpen?: () => void;
	onSave: (name: string) => Promise<unknown>;
	/** Reads the current name after somebody else has changed it. */
	onLoad?: () => Promise<string | undefined>;
};

/** The window with the name of a category, a new or an existing one. */
export function CategoryDialog({ trigger, title, discardTitle, onOpen, ...props }: Props) {
	const { change } = props;
	return (
		<FormDialog
			trigger={trigger}
			title={title}
			discardTitle={discardTitle}
			saving={change.isPending}
			onOpen={() => {
				change.reset();
				onOpen?.();
			}}
		>
			{(close) => <CategoryForm {...props} onSaved={close} />}
		</FormDialog>
	);
}

type FormProps = Pick<Props, "submit" | "name" | "change" | "onSave" | "onLoad"> & {
	onSaved: () => void;
};

function CategoryForm({ submit, name, change, onSave, onLoad, onSaved }: FormProps) {
	const element = useRef<HTMLFormElement>(null);
	const [stale, setStale] = useState(false);
	const [loading, setLoading] = useState(false);
	const refused = place(change.error);
	const focus = () => element.current?.querySelector("input")?.focus();

	const form = useForm({
		defaultValues: { name },
		validators: { onSubmit: categorySchema },
		onSubmitInvalid: focus,
		onSubmit: async ({ value }) => {
			try {
				await onSave(value.name.trim());
				onSaved();
			} catch (error) {
				if (isStale(error)) {
					setStale(true);
				} else if (place(error).first) {
					focus();
				}
			}
		},
	});

	const load = async () => {
		setLoading(true);
		const newest = await onLoad?.();
		setLoading(false);
		if (newest !== undefined) {
			form.reset({ name: newest });
			setStale(false);
			focus();
		}
	};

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
				{stale && <StaleNotice typed loading={loading} onLoad={load} />}
				{refused.rest != null && !isStale(refused.rest) && <ErrorAlert error={refused.rest} />}
				<form.Field name="name">
					{(field) => (
						<TextField
							label="Name"
							name="name"
							autoComplete="off"
							value={field.state.value}
							onChange={(event) => field.handleChange(event.target.value)}
							error={field.state.meta.errors[0]?.message ?? refused.texts.name}
						/>
					)}
				</form.Field>
			</DialogBody>
			{/* The mutation starts only after the validation, too late for a double click. */}
			<form.Subscribe selector={(state) => state.isSubmitting}>
				{(saving) => <DialogButtons saving={saving} submit={submit} />}
			</form.Subscribe>
		</form>
	);
}
