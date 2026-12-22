import { ApiError } from "#/api/ApiError";
import type { RefusalCode } from "#/api/generated/models";
import { groupThousands } from "#/components/MoneyText";

/** Every code of the API needs a text here, a missing one does not compile. */
const REFUSALS: Record<RefusalCode, string> = {
	"account.email_taken": "Another account already uses this e-mail.",
	"account.invalid_credentials":
		"Sign-in failed. Check the e-mail and password. After several wrong attempts wait 15 minutes or ask an administrator.",
	"account.last_administrator": "At least one active administrator must stay.",
	"account.own_password":
		"You cannot give yourself a temporary password. Change your password instead.",
	"account.own_roles": "You cannot change your own roles.",
	"account.own_status": "You cannot block or unblock your own account.",
	"account.password_change_required": "Change your temporary password first.",
	"account.role_required": "Choose at least one role.",
	"account.unknown_role": "There is no such role.",
	"account.weak_password": "Too short, too long or the same as the current password.",
	"account.wrong_current_password": "This is not your current password.",
	"category.name_taken": "Another category already has this name.",
	"customer.tax_number_not_allowed": "A person has no tax number.",
	"customer.tax_number_required": "A company needs a tax number.",
	"customer.tax_number_taken": "Another customer already has this tax number.",
	"general.currency_not_supported": "This currency is not supported.",
	"general.foreign_origin":
		"The request did not come from this application. Reload the page and try again.",
	"general.invalid_data": "Some fields need a correction.",
	"general.invalid_format": "This value has a wrong format.",
	"general.invalid_tax_number": "This is not a valid tax number of the chosen country.",
	"general.not_allowed": "You are not allowed to do this.",
	"general.not_found": "This no longer exists or never did.",
	"general.not_signed_in": "Your session has ended. Sign in again.",
	"general.out_of_range": "This value is out of the allowed range.",
	"general.required": "This field is required.",
	"general.stale_version":
		"Someone changed this in the meantime. Load the current data and try again.",
	"general.too_long": "This text is too long.",
	"general.unknown_country": "There is no such country.",
	"general.unknown_reference": "This choice no longer exists.",
	"invoice.already_paid": "This invoice is already paid.",
	"invoice.customer_inactive": "This customer is inactive. Choose another one.",
	"invoice.due_date_passed": "The due date has passed. Change it before sending.",
	"invoice.lines_from_order": "The customer and lines come from the order and cannot change.",
	"invoice.no_lines": "Add at least one line.",
	"invoice.not_draft": "This invoice is no longer a draft.",
	"invoice.not_sent": "This invoice is not waiting for a payment.",
	"invoice.order_already_invoiced": "This order already has an invoice.",
	"invoice.order_cancelled": "This order is cancelled, so it cannot be invoiced.",
	"invoice.evidence_not_needed":
		"Only a sent or paid invoice with 0% VAT for the EU takes evidence of export.",
	"invoice.vat_number_not_checked":
		"The EU VAT number of the customer has not been checked today yet. We keep asking VIES, so try again in a minute.",
	"order.customer_inactive": "This customer is inactive. Choose another one.",
	"order.duplicate_product": "This product is already on the order.",
	"order.has_active_invoice": "This order has an invoice. Cancel or delete the invoice first.",
	"order.invalid_discount": "A discount is from 0 to 100 percent, with at most two decimal places.",
	"order.key_already_used":
		"This order was already saved with other data. Look for it on the list of orders.",
	"order.no_lines": "Add at least one product.",
	"order.not_pending": "This order no longer waits to be shipped.",
	"order.not_shipped": "This order is not on its way.",
	"order.product_inactive": "One of the products is no longer sold.",
	"product.category_inactive": "This category is inactive. Choose another one.",
	"product.sku_taken": "Another product already has this SKU.",
	"purchase_order.already_received": "The goods have already been received.",
	"purchase_order.author_cannot_approve":
		"You wrote this purchase, so someone else has to approve such a large amount.",
	"purchase_order.duplicate_product": "This product is already on the purchase.",
	"purchase_order.key_already_used":
		"This purchase was already saved with other data. Look for it on the list of purchases.",
	"purchase_order.no_lines": "Add at least one product.",
	"purchase_order.not_approved": "This purchase is not approved.",
	"purchase_order.not_draft": "This purchase is no longer a draft.",
	"purchase_order.not_submitted": "This purchase is not waiting for an approval.",
	"purchase_order.product_inactive": "One of the products is no longer sold.",
	"purchase_order.supplier_inactive": "This supplier is inactive. Choose another one.",
	"stock.not_enough": "There are not that many pieces in stock.",
	"stock.reason_required": "Write why the stock is different.",
	"supplier.tax_number_taken": "Another supplier already has this tax number.",
	"tax.country_not_supported": "We do not deliver to this country yet.",
	"tax.exchange_rate_missing":
		"There is no exchange rate for today yet, so nothing can be done in EUR. Try again in a quarter of an hour.",
	"tax.unknown_category": "There is no such VAT category.",
	"tax.vat_number_invalid":
		"VIES says today that this VAT number is not valid, so it cannot be confirmed.",
	"tax.vat_number_not_needed": "This customer has no VAT number of another EU country.",
};

const FAILURE = "Something went wrong. Try again in a moment.";

/** The limit is the largest number that would be accepted, when the API gives it. */
export function refusalText(code: RefusalCode, limit?: number): string {
	return code === "stock.not_enough" && limit !== undefined ? stockText(limit) : REFUSALS[code];
}

export function stockText(available: number) {
	return available > 0 ? `Only ${groupThousands(String(available))} in stock.` : "Out of stock.";
}

/** A text for any error, also one that is not a refusal. */
export function errorText(error: unknown): string {
	return error instanceof ApiError && error.code ? refusalText(error.code) : FAILURE;
}
