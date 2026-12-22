import { createServerFn } from "@tanstack/react-start";
import { showReceivables, showStockValue } from "#/api/generated/endpoints/reports/reports";

export const showStockValueFn = createServerFn({ method: "GET" }).handler(() => showStockValue());

export const showReceivablesFn = createServerFn({ method: "GET" }).handler(() => showReceivables());
