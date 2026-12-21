import { Ban, CircleCheck } from "lucide-react";
import type { AccountStatus } from "#/api/generated/models";
import { ACCOUNT_STATUS_NAMES } from "#/texts/accounts";

export function AccountStatusMark({ status }: { status: AccountStatus }) {
	const active = status === "active";
	const Icon = active ? CircleCheck : Ban;
	return (
		<span
			className={`inline-flex items-center gap-1.5 font-semibold whitespace-nowrap ${active ? "text-delivered" : "text-cancelled"}`}
		>
			<Icon className="size-4" aria-hidden />
			{ACCOUNT_STATUS_NAMES[status]}
		</span>
	);
}
