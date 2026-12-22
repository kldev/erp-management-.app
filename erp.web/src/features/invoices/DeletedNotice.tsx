import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { SuccessAlert } from "#/components/SuccessAlert";
import { DELETED_INVOICE_KEY } from "#/features/invoices/invoiceQueries";

/** Shown once, to the person who has just deleted a draft. Its page is gone, so this takes the focus. */
export function DeletedNotice() {
	const queryClient = useQueryClient();
	const [buyerName] = useState(() => queryClient.getQueryData<string>(DELETED_INVOICE_KEY));
	const notice = useRef<HTMLDivElement>(null);
	useEffect(() => {
		notice.current?.focus();
		queryClient.removeQueries({ queryKey: DELETED_INVOICE_KEY });
	}, [queryClient]);
	return (
		buyerName !== undefined && (
			<div ref={notice} tabIndex={-1} className="wrap-anywhere">
				<SuccessAlert>The draft for {buyerName} has been deleted.</SuccessAlert>
			</div>
		)
	);
}
