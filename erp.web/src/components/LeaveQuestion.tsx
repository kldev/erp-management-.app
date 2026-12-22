import { useBlocker } from "@tanstack/react-router";
import { ConfirmDialog } from "#/components/ConfirmDialog";

type Props = {
	title: string;
	/** Asked at the moment of leaving. */
	isTyped: () => boolean;
};

/** Belongs to a page with a long form. Closing the tab gets the question of the browser. */
export function LeaveQuestion({ title, isTyped }: Props) {
	const leaving = useBlocker({
		shouldBlockFn: isTyped,
		enableBeforeUnload: isTyped,
		withResolver: true,
	});
	return (
		<ConfirmDialog
			open={leaving.status === "blocked"}
			title={title}
			keep="Keep editing"
			confirm="Discard"
			onKeep={() => leaving.reset?.()}
			onConfirm={() => leaving.proceed?.()}
		>
			What you have typed will be lost.
		</ConfirmDialog>
	);
}
