import { createServerFn } from "@tanstack/react-start";
import { createCustomer, listCustomers } from "#/api/generated/endpoints/customers/customers";
import { pageParams } from "#/api/page";
import { customerFiltersSchema, customerSchema } from "#/features/customers/schemas";

export const listCustomersFn = createServerFn({ method: "GET" })
	.validator(customerFiltersSchema)
	.handler(({ data: { search, kind, status, page } }) =>
		listCustomers({
			search,
			kind,
			active: status && status === "active",
			...pageParams(page),
		}),
	);

export const createCustomerFn = createServerFn({ method: "POST" })
	.validator(customerSchema)
	.handler(({ data }) => createCustomer(data));
