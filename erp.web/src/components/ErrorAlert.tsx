import { CircleAlert } from "lucide-react";
import type { ReactNode } from "react";
import { Alert, AlertTitle } from "#/components/ui/alert";
import { errorText } from "#/texts/refusals";

/** Why something failed, in words. The action, e.g. a retry, is below the text. */
export function ErrorAlert({ error, children }: { error: unknown; children?: ReactNode }) {
	return (
		<Alert variant="destructive" className="border-destructive/40 px-4 py-3">
			<CircleAlert aria-hidden />
			<AlertTitle>{errorText(error)}</AlertTitle>
			{children && <div className="col-start-2 mt-2">{children}</div>}
		</Alert>
	);
}
