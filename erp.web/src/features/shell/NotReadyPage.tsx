import { useMatches } from "@tanstack/react-router";
import { Page } from "#/components/Page";

/** Holds the place of a screen, so the menu and the access to it already work. */
export function NotReadyPage() {
	const title = useMatches({ select: (matches) => matches.at(-1)?.staticData.title });
	return (
		<Page title={title ?? ""}>
			<p className="text-muted-foreground">This screen is not ready yet.</p>
		</Page>
	);
}
