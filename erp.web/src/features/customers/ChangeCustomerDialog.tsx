import { Pencil } from "lucide-react";
import type { ReactNode, RefObject } from "react";
import { isStale } from "#/api/placeErrors";
import { ErrorAlert } from "#/components/ErrorAlert";
import { DialogBody, DialogButtons, FormDialog } from "#/components/FormDialog";
import { StaleNotice } from "#/components/StaleNotice";
import { Button } from "#/components/ui/button";

type DialogProps = {
	/** What changes, inside a sentence. */
	name: string;
	/** Another change of this customer is being saved. */
	busy: boolean;
	onOpen: () => void;
	children: (close: () => void) => ReactNode;
};

/** The button and the window of one part of a customer. */
export function ChangeCustomerDialog({ name, busy, onOpen, children }: DialogProps) {
	return (
		<FormDialog
			trigger={
				<Button variant="outline" size="sm" disabled={busy} focusableWhenDisabled>
					<Pencil aria-hidden />
					Change {name}
				</Button>
			}
			title={`Change ${name}`}
			discardTitle={`Discard the new ${name}?`}
			onOpen={onOpen}
		>
			{children}
		</FormDialog>
	);
}

type FormProps = {
	element: RefObject<HTMLFormElement | null>;
	/** Somebody else has saved first. */
	stale: boolean;
	loading: boolean;
	onLoad: () => void;
	/** What does not belong to any field. */
	error: unknown;
	saving: boolean;
	onSubmit: () => void;
	children: ReactNode;
};

export function ChangeCustomerForm({ element, error, onSubmit, children, ...props }: FormProps) {
	return (
		<form
			ref={element}
			noValidate
			className="flex min-h-0 flex-col"
			onSubmit={(event) => {
				event.preventDefault();
				onSubmit();
			}}
		>
			<DialogBody>
				{props.stale && <StaleNotice typed loading={props.loading} onLoad={props.onLoad} />}
				{error != null && !isStale(error) && <ErrorAlert error={error} />}
				{children}
			</DialogBody>
			<DialogButtons saving={props.saving} submit="Save" />
		</form>
	);
}
