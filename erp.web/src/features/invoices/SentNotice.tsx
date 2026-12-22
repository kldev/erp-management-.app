import { CircleAlert } from "lucide-react";
import type { MoneyBody, SentInvoiceResponse } from "#/api/generated/models";
import { MoneyText } from "#/components/MoneyText";
import { SuccessAlert } from "#/components/SuccessAlert";
import { Alert, AlertTitle } from "#/components/ui/alert";

type Props = {
	sent: SentInvoiceResponse;
	/** The total that the person saw on the draft and agreed to. */
	expected: MoneyBody;
};

export function SentNotice({ sent: { number, grossTotal }, expected }: Props) {
	if (grossTotal.amount === expected.amount && grossTotal.currency === expected.currency) {
		return <SuccessAlert>Sent as {number}</SuccessAlert>;
	}
	return (
		<Alert role="status" className="border-now/50 bg-now-soft px-4 py-3">
			<CircleAlert className="text-pending" aria-hidden />
			<AlertTitle>
				<strong>VAT rates changed since this draft was saved.</strong> {number} was sent for{" "}
				<MoneyText value={grossTotal} /> instead of <MoneyText value={expected} />.
			</AlertTitle>
		</Alert>
	);
}
