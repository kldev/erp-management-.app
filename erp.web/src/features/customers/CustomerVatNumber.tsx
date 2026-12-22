import { useQuery } from "@tanstack/react-query";
import { type ReactNode, type RefObject, useRef } from "react";
import type { CustomerResponse } from "#/api/generated/models";
import { DetailPart } from "#/components/DetailPart";
import { DetailRow } from "#/components/DetailRow";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Button } from "#/components/ui/button";
import { Skeleton } from "#/components/ui/skeleton";
import { VatNumberMark } from "#/components/VatNumberMark";
import { customerVatNumberQuery } from "#/features/customers/customerQueries";
import { EU_COUNTRIES } from "#/texts/countries";

/** The button goes away after a confirmation, so the focus goes to the result. */
export type ConfirmAction = (result: RefObject<HTMLElement | null>) => ReactNode;

type Props = {
	customer: CustomerResponse;
	/** For people who may confirm the number. Shown only while there is no result. */
	action?: ConfirmAction;
};

/** Only companies with a number of another EU country have this part. */
export function CustomerVatNumber({ customer, action }: Props) {
	const country = customer.taxNumber?.country;
	return customer.kind === "company" &&
		country &&
		country !== "PL" &&
		EU_COUNTRIES.includes(country) ? (
		<VatNumberResult customer={customer} action={action} />
	) : null;
}

function VatNumberResult({ customer, action }: Props) {
	const { data, error, refetch } = useQuery(customerVatNumberQuery(customer));
	const result = useRef<HTMLDivElement>(null);
	const status = data?.status;

	return (
		<DetailPart action={status === "not_checked" && action?.(result)}>
			<DetailRow name="EU VAT number">
				{data ? (
					<div ref={result} tabIndex={-1} className="grid gap-0.5">
						<VatNumberMark value={data} />
						{status === "not_checked" && (
							<p className="text-sm text-muted-foreground">
								VIES is asked when a draft of an invoice needs it.
							</p>
						)}
					</div>
				) : error ? (
					<ErrorAlert error={error}>
						<Button variant="outline" className="text-foreground" onClick={() => refetch()}>
							Try again
						</Button>
					</ErrorAlert>
				) : (
					<Skeleton className="h-5 w-32" />
				)}
			</DetailRow>
		</DetailPart>
	);
}
