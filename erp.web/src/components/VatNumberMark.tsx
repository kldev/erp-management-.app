import { CircleCheck, CircleX, Clock } from "lucide-react";
import type { CustomerVatNumberResponse } from "#/api/generated/models";
import { DateTimeText } from "#/components/DateTimeText";
import { VAT_NUMBER_STATUS_NAMES } from "#/texts/vatNumbers";

const LOOKS = {
	valid: { icon: CircleCheck, color: "text-delivered" },
	invalid: { icon: CircleX, color: "text-destructive" },
	not_checked: { icon: Clock, color: "text-pending" },
	not_needed: null,
} as const;

type Props = {
	value: CustomerVatNumberResponse;
	/** The result of a sent invoice is from its issue date and does not end with the day. */
	sent?: boolean;
};

/** What is known about a VAT number of another EU country, and from whom. */
export function VatNumberMark({ value, sent }: Props) {
	const look = LOOKS[value.status];
	if (!look) {
		return null;
	}
	return (
		<>
			<span className={`inline-flex items-center gap-1.5 font-semibold ${look.color}`}>
				<look.icon className="size-4" aria-hidden />
				{sent && value.status === "valid" ? "Valid" : VAT_NUMBER_STATUS_NAMES[value.status]}
			</span>
			{value.checkedAt && (
				<p className="text-sm text-muted-foreground">
					{value.source === "manual"
						? `Confirmed without VIES by ${value.confirmedBy}, `
						: "Checked in VIES, "}
					<DateTimeText value={value.checkedAt} />
				</p>
			)}
			{value.note && <p className="text-sm">{value.note}</p>}
		</>
	);
}
