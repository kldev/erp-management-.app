import { useForm } from "@tanstack/react-form";
import { type ReactNode, useRef } from "react";
import { placeErrors } from "#/api/placeErrors";
import { DateField } from "#/components/DateField";
import { dayInPoland, dayText, readDay } from "#/components/days";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons } from "#/components/FormDialog";
import { suggestedDueDate } from "#/features/invoices/dueDate";
import { dueDateFormSchema } from "#/features/invoices/schemas";

const place = (error: unknown) => placeErrors(error, ["dueDate"]);

type Props = {
	/** The date of a draft. A passed one is replaced, because the invoice could not be sent with it. */
	current?: string;
	submit: string;
	/** Of the last try. */
	error: unknown;
	/** The error is already explained by the children. */
	explained?: boolean;
	onSave: (dueDate: string) => Promise<void>;
	/** Above the field. */
	children?: ReactNode;
};

/** The inside of a window that asks only for the last day to pay. */
export function DueDateForm({ current, submit, error, explained, onSave, children }: Props) {
	const element = useRef<HTMLFormElement>(null);
	const refused = place(error);
	const focus = () => element.current?.querySelector("input")?.focus();
	const form = useForm({
		defaultValues: {
			dueDate: dayText(current && current >= dayInPoland() ? current : suggestedDueDate()),
		},
		validators: { onSubmit: dueDateFormSchema },
		onSubmitInvalid: focus,
		onSubmit: async ({ value }) => {
			try {
				await onSave(dueDateFormSchema.parse(value).dueDate);
			} catch (failure) {
				if (place(failure).first) {
					focus();
				}
			}
		},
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
				{refused.rest != null && !explained && <ErrorAlert error={refused.rest} />}
				{children}
				<form.Field name="dueDate">
					{({ state, handleChange }) => (
						<DateField
							label="Due date"
							name="dueDate"
							hint={
								isPast(state.value)
									? "This day has passed. The invoice cannot be sent with it."
									: "The last day to pay"
							}
							value={state.value}
							onChange={handleChange}
							error={state.meta.errors[0]?.message ?? refused.texts.dueDate}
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

function isPast(typed: string) {
	const day = readDay(typed);
	return day !== undefined && day < dayInPoland();
}
