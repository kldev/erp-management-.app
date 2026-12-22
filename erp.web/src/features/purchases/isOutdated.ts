import { ApiError } from "#/api/ApiError";
import { isStale } from "#/api/placeErrors";

const CODES = [
	"purchase_order.not_draft",
	"purchase_order.not_submitted",
	"purchase_order.not_approved",
	"purchase_order.already_received",
	"general.not_found",
];

/** Only what fits the status is offered, so such a refusal means that the status on the page is old. */
export function isOutdated(error: unknown) {
	return isStale(error) || (error instanceof ApiError && CODES.includes(error.code ?? ""));
}
