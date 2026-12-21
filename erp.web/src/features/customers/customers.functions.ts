import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import { activeChangeSchema } from "#/api/activeChange";
import {
	activateCustomer,
	changeCustomerAddress,
	changeCustomerDetails,
	changeCustomerEmail,
	changeCustomerPhone,
	createCustomer,
	deactivateCustomer,
	getCustomer,
	listCustomers,
} from "#/api/generated/endpoints/customers/customers";
import { pageParams } from "#/api/page";
import {
	customerAddressChangeSchema,
	customerDetailsChangeSchema,
	customerEmailChangeSchema,
	customerFiltersSchema,
	customerIdSchema,
	customerPhoneChangeSchema,
	customerSchema,
} from "#/features/customers/schemas";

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

export const getCustomerFn = createServerFn({ method: "GET" })
	.validator(customerIdSchema)
	.handler(({ data: id }) => getCustomer(id));

export const changeCustomerDetailsFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: customerIdSchema, body: customerDetailsChangeSchema }))
	.handler(({ data: { id, body } }) => changeCustomerDetails(id, body));

export const changeCustomerAddressFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: customerIdSchema, body: customerAddressChangeSchema }))
	.handler(({ data: { id, body } }) => changeCustomerAddress(id, body));

export const changeCustomerEmailFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: customerIdSchema, body: customerEmailChangeSchema }))
	.handler(({ data: { id, body } }) => changeCustomerEmail(id, body));

export const changeCustomerPhoneFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: customerIdSchema, body: customerPhoneChangeSchema }))
	.handler(({ data: { id, body } }) => changeCustomerPhone(id, body));

export const changeCustomerActiveFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: customerIdSchema, body: activeChangeSchema }))
	.handler(({ data: { id, body } }) => {
		const { active, version } = body;
		return active ? activateCustomer(id, { version }) : deactivateCustomer(id, { version });
	});
