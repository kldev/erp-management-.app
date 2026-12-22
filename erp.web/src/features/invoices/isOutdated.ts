import { ApiError } from "#/api/ApiError";
import { isStale } from "#/api/placeErrors";

const CODES = [
	"invoice.not_draft",
	"invoice.not_sent",
	"invoice.already_paid",
	"invoice.evidence_not_needed",
	"general.not_found",
];

/** Only what fits the status is offered, so such a refusal means that the status on the page is old. */
export function isOutdated(error: unknown) {
	return isStale(error) || (error instanceof ApiError && CODES.includes(error.code ?? ""));
}
