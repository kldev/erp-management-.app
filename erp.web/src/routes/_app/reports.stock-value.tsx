import { createFileRoute } from "@tanstack/react-router";
import { stockValueQuery } from "#/features/reports/reportQueries";
import { StockValuePage } from "#/features/reports/StockValuePage";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/reports/stock-value")({
	staticData: { title: "Stock value", group: "Reports", permission: "reports.read" },
	loader: ({ context: { queryClient } }) =>
		loadPage(queryClient, "reports.read", () => queryClient.query(stockValueQuery)),
	component: StockValuePage,
});
