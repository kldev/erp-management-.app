import { Dialog } from "@base-ui/react/dialog";
import { X } from "lucide-react";
import {
	createContext,
	type ReactElement,
	type ReactNode,
	type RefObject,
	useCallback,
	useContext,
	useLayoutEffect,
	useRef,
	useState,
} from "react";
import { ConfirmDialog } from "#/components/ConfirmDialog";
import { SubmitButton } from "#/components/SubmitButton";
import { Button } from "#/components/ui/button";

/** Whether the form is being saved. The buttons know it first, before the mutation starts. */
const Saving = createContext<RefObject<boolean>>({ current: false });

/** Tells the window that something was entered. */
const Typed = createContext<() => void>(() => {});

/** For controls that change without an event of the browser, e.g. a day chosen in a calendar. */
export const useMarkTyped = () => useContext(Typed);

type Props = {
	/** The button that opens it. */
	trigger: ReactElement;
	title: string;
	/** The question about losing what has been typed. */
	discardTitle: string;
	onOpen: () => void;
	/** What gets the focus after closing. Without it the button that opened the window. */
	finalFocus?: () => HTMLElement | true | null;
	/** The form. It starts empty each time, and closes the dialog after it has saved. */
	children: (close: () => void) => ReactNode;
};

/** A window with a short form, which ends with DialogButtons. While it is saving, it cannot be closed. A click next to it does nothing, and typed text is never lost without a question. */
export function FormDialog({ trigger, title, discardTitle, onOpen, finalFocus, children }: Props) {
	const [open, setOpen] = useState(false);
	const [asking, setAsking] = useState(false);
	const saving = useRef(false);
	const typed = useRef(false);
	const markTyped = useCallback(() => {
		typed.current = true;
	}, []);
	const popup = useRef<HTMLDivElement>(null);

	const change = (next: boolean) => {
		if (next) {
			typed.current = false;
			onOpen();
			setOpen(true);
		} else if (typed.current) {
			setAsking(!saving.current);
		} else {
			setOpen(false);
		}
	};

	return (
		<Dialog.Root open={open} onOpenChange={change} disablePointerDismissal>
			<Dialog.Trigger render={trigger} />
			<Dialog.Portal>
				<Dialog.Backdrop className="fixed inset-0 bg-ink/45" />
				<Dialog.Popup
					ref={popup}
					// The first field, not the close button. After a touch it would cover the window with a keyboard.
					initialFocus={(how) =>
						how === "touch" ? popup.current : popup.current?.querySelector("input")
					}
					finalFocus={finalFocus}
					className="fixed top-1/2 left-1/2 flex max-h-[calc(100dvh-2rem)] w-[calc(100%-2rem)] max-w-160 -translate-1/2 flex-col rounded-xl bg-card shadow-dialog outline-none"
					onChange={markTyped}
				>
					<div className="flex items-center justify-between border-b border-line py-2 pr-2 pl-4">
						<Dialog.Title className="text-lg">{title}</Dialog.Title>
						<Dialog.Close render={<Button variant="ghost" size="icon" aria-label="Close" />}>
							<X aria-hidden />
						</Dialog.Close>
					</div>
					<Typed value={markTyped}>
						<Saving value={saving}>{children(() => setOpen(false))}</Saving>
					</Typed>
				</Dialog.Popup>
			</Dialog.Portal>
			<ConfirmDialog
				open={asking}
				title={discardTitle}
				keep="Keep editing"
				confirm="Discard"
				onKeep={() => setAsking(false)}
				onConfirm={() => {
					setAsking(false);
					setOpen(false);
				}}
			>
				What you have typed will be lost.
			</ConfirmDialog>
		</Dialog.Root>
	);
}

/** Only this part scrolls when the window is low. */
export function DialogBody({ children }: { children: ReactNode }) {
	return <div className="grid min-h-0 gap-4 overflow-y-auto p-4">{children}</div>;
}

export function DialogButtons({ saving, submit }: { saving: boolean; submit: string }) {
	const shared = useContext(Saving);
	useLayoutEffect(() => {
		shared.current = saving;
		return () => {
			shared.current = false;
		};
	}, [shared, saving]);
	return (
		<div className="flex justify-end gap-2 rounded-b-xl border-t bg-muted px-4 py-2.5">
			<Dialog.Close disabled={saving} render={<Button variant="outline" />}>
				Cancel
			</Dialog.Close>
			<SubmitButton saving={saving}>{submit}</SubmitButton>
		</div>
	);
}
