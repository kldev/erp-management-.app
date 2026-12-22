import { createServerFn } from "@tanstack/react-start";
import {
	showDashboard,
	showReceivables,
	showSales,
	showStockValue,
} from "#/api/generated/endpoints/reports/reports";
import { periodSchema } from "#/features/reports/period";

export const showSalesFn = createServerFn({ method: "GET" })
	.validator(periodSchema)
	.handler(({ data }) => showSales(data));

export const showStockValueFn = createServerFn({ method: "GET" }).handler(() => showStockValue());

export const showReceivablesFn = createServerFn({ method: "GET" }).handler(() => showReceivables());

export const showDashboardFn = createServerFn({ method: "GET" }).handler(() => showDashboard());
