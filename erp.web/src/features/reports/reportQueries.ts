import { keepPreviousData, queryOptions } from "@tanstack/react-query";
import type { Period } from "#/features/reports/period";
import {
	showDashboardFn,
	showReceivablesFn,
	showSalesFn,
	showStockValueFn,
} from "#/features/reports/reports.functions";

const REPORTS_KEY = ["reports"];

// The browser does not ask again for what has just come with the page.
const staleTime = 5_000;

export function salesQuery(period: Period) {
	return queryOptions({
		queryKey: [...REPORTS_KEY, "sales", period],
		queryFn: () => showSalesFn({ data: period }),
		// The last report stays in place until the next one comes.
		placeholderData: keepPreviousData,
		staleTime,
	});
}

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

export const dashboardQuery = queryOptions({
	queryKey: [...REPORTS_KEY, "dashboard"],
	queryFn: () => showDashboardFn(),
	staleTime,
});
