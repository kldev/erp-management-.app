import { createFileRoute } from "@tanstack/react-router";
import { HomePage } from "#/features/home/HomePage";
import { dashboardQuery } from "#/features/reports/reportQueries";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/")({
	staticData: { title: "Home" },
	loader: ({ context: { queryClient } }) =>
		loadPage(queryClient, undefined, () => queryClient.query(dashboardQuery)),
	component: HomePage,
});
