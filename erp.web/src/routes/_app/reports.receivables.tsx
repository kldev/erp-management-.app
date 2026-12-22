import { createFileRoute } from "@tanstack/react-router";
import { ReceivablesPage } from "#/features/reports/ReceivablesPage";
import { receivablesQuery } from "#/features/reports/reportQueries";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/reports/receivables")({
	staticData: { title: "Receivables", group: "Reports", permission: "reports.read" },
	loader: ({ context: { queryClient } }) =>
		loadPage(queryClient, "reports.read", () => queryClient.query(receivablesQuery)),
	component: ReceivablesPage,
});
