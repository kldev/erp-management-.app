import { AlertDialog } from "@base-ui/react/alert-dialog";
import { type ReactNode, useRef } from "react";
import { Button } from "#/components/ui/button";

type Props = {
	open: boolean;
	title: string;
	/** What will happen. */
	children: ReactNode;
	/** Names of what each button does, not "Yes" and "No". */
	keep: string;
	confirm: string;
	/** For something a person does every day, even though it cannot be undone. */
	ordinary?: boolean;
	onKeep: () => void;
	onConfirm: () => void;
};

/** A question before something that cannot be undone. Enter pressed by habit does no harm: the safe button has the focus. */
export function ConfirmDialog({
	open,
	title,
	children,
	keep,
	confirm,
	ordinary,
	onKeep,
	onConfirm,
}: Props) {
	const safe = useRef<HTMLButtonElement>(null);
	return (
		<AlertDialog.Root open={open} onOpenChange={(next) => next || onKeep()}>
			<AlertDialog.Portal>
				<AlertDialog.Backdrop forceRender className="fixed inset-0 bg-ink/45" />
				<AlertDialog.Popup
					initialFocus={safe}
					className="fixed top-1/2 left-1/2 w-[calc(100%-2rem)] max-w-105 -translate-1/2 rounded-xl bg-card shadow-dialog outline-none"
				>
					<AlertDialog.Title className="border-b border-line px-4 py-3 text-lg">
						{title}
					</AlertDialog.Title>
					<AlertDialog.Description render={<div />} className="p-4">
						{children}
					</AlertDialog.Description>
					<div className="flex justify-end gap-2 rounded-b-xl border-t bg-muted px-4 py-2.5">
						<Button ref={safe} variant="outline" onClick={onKeep}>
							{keep}
						</Button>
						<Button variant={ordinary ? "default" : "destructive"} onClick={onConfirm}>
							{confirm}
						</Button>
					</div>
				</AlertDialog.Popup>
			</AlertDialog.Portal>
		</AlertDialog.Root>
	);
}
