import { CircleAlert, RefreshCw } from "lucide-react";
import { useEffect, useRef } from "react";
import { Alert, AlertTitle } from "#/components/ui/alert";
import { Button } from "#/components/ui/button";

/** Somebody else saved first. Nothing typed is lost until the person decides. */
export function StaleNotice({ loading, onLoad }: { loading: boolean; onLoad: () => void }) {
	const notice = useRef<HTMLDivElement>(null);
	// The refused form may be far below. Not the button: Enter pressed again by habit would drop the text.
	useEffect(() => notice.current?.focus(), []);
	return (
		<Alert ref={notice} tabIndex={-1} className="border-now/50 bg-now-soft px-4 py-3">
			<CircleAlert className="text-pending" aria-hidden />
			<AlertTitle>
				<strong>Someone changed this in the meantime.</strong> Your text is still here. Loading the
				current data replaces it.
			</AlertTitle>
			<div className="col-start-2 mt-2">
				<Button variant="outline" disabled={loading} focusableWhenDisabled onClick={onLoad}>
					<RefreshCw aria-hidden />
					Load current data
				</Button>
			</div>
		</Alert>
	);
}
