import type { Permission } from "#/api/generated/models";

declare module "@tanstack/react-router" {
	/** What a route says about itself. The menu, the path and the access check all read it from here. */
	interface StaticDataRouteOption {
		title?: string;
		/** Group of the menu. */
		group?: string;
		/** Without it every signed-in person may open the page. */
		permission?: Permission;
	}
}
