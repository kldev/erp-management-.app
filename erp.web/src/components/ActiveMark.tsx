import { CircleCheck, CircleMinus } from "lucide-react";

/** Whether something can be chosen in new documents. */
export function ActiveMark({ active }: { active: boolean }) {
	const Icon = active ? CircleCheck : CircleMinus;
	return (
		<span
			className={`inline-flex items-center gap-1.5 font-semibold whitespace-nowrap ${active ? "text-delivered" : "text-cancelled"}`}
		>
			<Icon className="size-4" aria-hidden />
			{active ? "Active" : "Inactive"}
		</span>
	);
}
