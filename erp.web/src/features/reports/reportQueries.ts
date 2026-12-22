import { queryOptions } from "@tanstack/react-query";
import { showReceivablesFn, showStockValueFn } from "#/features/reports/reports.functions";

const REPORTS_KEY = ["reports"];

// The browser does not ask again for what has just come with the page.
const staleTime = 5_000;

export const stockValueQuery = queryOptions({
	queryKey: [...REPORTS_KEY, "stock-value"],
	queryFn: () => showStockValueFn(),
	staleTime,
});

export const receivablesQuery = queryOptions({
	queryKey: [...REPORTS_KEY, "receivables"],
	queryFn: () => showReceivablesFn(),
	staleTime,
});
