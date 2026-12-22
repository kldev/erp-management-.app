import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import { activeChangeSchema } from "#/api/activeChange";
import {
	activateSupplier,
	changeSupplierAddress,
	changeSupplierDetails,
	changeSupplierEmail,
	changeSupplierPhone,
	createSupplier,
	deactivateSupplier,
	getSupplier,
	listSuppliers,
} from "#/api/generated/endpoints/suppliers/suppliers";
import { pageParams } from "#/api/page";
import {
	supplierAddressChangeSchema,
	supplierDetailsChangeSchema,
	supplierEmailChangeSchema,
	supplierFiltersSchema,
	supplierIdSchema,
	supplierPhoneChangeSchema,
	supplierSchema,
} from "#/features/suppliers/schemas";

export const listSuppliersFn = createServerFn({ method: "GET" })
	.validator(supplierFiltersSchema)
	.handler(({ data: { search, status, page } }) =>
		listSuppliers({
			search,
			active: status && status === "active",
			...pageParams(page),
		}),
	);

export const createSupplierFn = createServerFn({ method: "POST" })
	.validator(supplierSchema)
	.handler(({ data }) => createSupplier(data));

export const getSupplierFn = createServerFn({ method: "GET" })
	.validator(supplierIdSchema)
	.handler(({ data: id }) => getSupplier(id));

export const changeSupplierDetailsFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: supplierIdSchema, body: supplierDetailsChangeSchema }))
	.handler(({ data: { id, body } }) => changeSupplierDetails(id, body));

export const changeSupplierAddressFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: supplierIdSchema, body: supplierAddressChangeSchema }))
	.handler(({ data: { id, body } }) => changeSupplierAddress(id, body));

export const changeSupplierEmailFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: supplierIdSchema, body: supplierEmailChangeSchema }))
	.handler(({ data: { id, body } }) => changeSupplierEmail(id, body));

export const changeSupplierPhoneFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: supplierIdSchema, body: supplierPhoneChangeSchema }))
	.handler(({ data: { id, body } }) => changeSupplierPhone(id, body));

export const changeSupplierActiveFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: supplierIdSchema, body: activeChangeSchema }))
	.handler(({ data: { id, body } }) => {
		const { active, version } = body;
		return active ? activateSupplier(id, { version }) : deactivateSupplier(id, { version });
	});
