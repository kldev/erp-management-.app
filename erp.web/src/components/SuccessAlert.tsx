import { CircleCheck } from "lucide-react";
import type { ReactNode } from "react";
import { Alert, AlertTitle } from "#/components/ui/alert";

export function SuccessAlert({ children }: { children: ReactNode }) {
	return (
		<Alert role="status" className="bg-accent px-4 py-3">
			<CircleCheck aria-hidden />
			<AlertTitle>{children}</AlertTitle>
		</Alert>
	);
}
