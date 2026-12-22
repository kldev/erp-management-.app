import { CalendarDays } from "lucide-react";
import { useState } from "react";
import type { InvoiceResponse } from "#/api/generated/models";
import { FormDialog } from "#/components/FormDialog";
import { StaleNotice } from "#/components/StaleNotice";
import { Button } from "#/components/ui/button";
import { DueDateForm } from "#/features/invoices/DueDateForm";
import type { useChangeDueDate } from "#/features/invoices/invoiceQueries";
import { isOutdated } from "#/features/invoices/isOutdated";

type Props = {
	invoice: InvoiceResponse;
	change: ReturnType<typeof useChangeDueDate>;
	/** Something else is being saved. */
	busy: boolean;
	loading: boolean;
	onOpen: () => void;
	onRead: () => Promise<InvoiceResponse | undefined>;
};

export function ChangeDueDateDialog({ busy, onOpen, ...props }: Props) {
	return (
		<FormDialog
			trigger={
				<Button variant="outline" disabled={busy} focusableWhenDisabled>
					<CalendarDays aria-hidden />
					Change due date
				</Button>
			}
			title="Change due date"
			discardTitle="Discard the new due date?"
			onOpen={onOpen}
		>
			{(close) => <ChangeForm {...props} onSaved={close} />}
		</FormDialog>
	);
}

type FormProps = Omit<Props, "busy" | "onOpen"> & { onSaved: () => void };

function ChangeForm({ invoice, change, loading, onRead, onSaved }: FormProps) {
	// Newer data from the background does not count as seen, so a change of somebody else is still noticed.
	const [seen, setSeen] = useState(invoice.version);
	const outdated = isOutdated(change.error);
	return (
		<DueDateForm
			// Loaded data replaces what was typed.
			key={seen}
			current={invoice.dueDate}
			submit="Save"
			error={change.error}
			explained={outdated}
			onSave={async (dueDate) => {
				await change.mutateAsync({ dueDate, version: seen });
				onSaved();
			}}
		>
			{outdated && (
				<StaleNotice
					typed
					loading={loading}
					onLoad={async () => {
						// When it is no longer a draft, this window goes away with its button.
						const newest = await onRead();
						if (newest) {
							change.reset();
							setSeen(newest.version);
						}
					}}
				/>
			)}
		</DueDateForm>
	);
}
