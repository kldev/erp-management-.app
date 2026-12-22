import type { Permission } from "#/api/generated/models";

/** The page above, e.g. the list of a card. */
type Parent = {
	title: string;
	to:
		| "/accounts"
		| "/customers"
		| "/orders"
		| "/invoices"
		| "/products"
		| "/purchases"
		| "/suppliers";
};

declare module "@tanstack/react-router" {
	/** What a route says about itself. The menu, the path and the access check all read it from here. */
	interface StaticDataRouteOption {
		title?: string;
		/** Group of the menu. */
		group?: string;
		parent?: Parent;
		/** A hook with the name of what the page shows. The path uses it instead of the title. */
		useName?: () => string | undefined;
		/** Without it every signed-in person may open the page. */
		permission?: Permission;
	}
}
