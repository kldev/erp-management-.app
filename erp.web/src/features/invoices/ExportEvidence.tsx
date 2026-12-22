import { LoaderCircle, Trash2, TriangleAlert } from "lucide-react";
import { useRef, useState } from "react";
import type { ExportEvidenceResponse, InvoiceResponse } from "#/api/generated/models";
import { ConfirmDialog } from "#/components/ConfirmDialog";
import { DateText } from "#/components/DateText";
import { DateTimeText } from "#/components/DateTimeText";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Section } from "#/components/Section";
import { StaleNotice } from "#/components/StaleNotice";
import { Button } from "#/components/ui/button";
import { AddEvidenceDialog } from "#/features/invoices/AddEvidenceDialog";
import { useAddEvidence, useRemoveEvidence } from "#/features/invoices/invoiceQueries";
import { isOutdated } from "#/features/invoices/isOutdated";
import { EVIDENCE_KIND_NAMES } from "#/texts/invoices";

type Props = {
	invoice: InvoiceResponse;
	canManage: boolean;
	loading: boolean;
	onRead: () => Promise<InvoiceResponse | undefined>;
};

/** Without a document saying that the goods left Poland the 0% VAT cannot be defended. */
export function ExportEvidence({ invoice, canManage, loading, onRead }: Props) {
	const { status, evidence, version } = invoice;
	const open = status === "sent" || status === "paid";
	const add = useAddEvidence(invoice.id);
	const remove = useRemoveEvidence(invoice.id);
	const [asked, setAsked] = useState<ExportEvidenceResponse>();
	const content = useRef<HTMLDivElement>(null);
	const outdated = isOutdated(remove.error);
	// The pressed button may be gone.
	const focusContent = () => content.current?.focus();

	if (!needsEvidence(invoice)) {
		return null;
	}
	return (
		<Section title="Export evidence">
			<div ref={content} tabIndex={-1} className="grid max-w-160 gap-4">
				{outdated ? (
					<StaleNotice
						typed={false}
						loading={loading}
						onLoad={async () => {
							await onRead();
							remove.reset();
							focusContent();
						}}
					/>
				) : (
					remove.error != null && <ErrorAlert error={remove.error} />
				)}
				<p role="status" className="font-medium text-delivered empty:hidden">
					{add.isSuccess && "The evidence has been added."}
					{remove.isSuccess && "The evidence has been removed."}
				</p>
				{open && evidence.length === 0 && (
					<div className="grid gap-1">
						<p className="flex items-center gap-1.5 font-semibold text-pending">
							<TriangleAlert className="size-4 shrink-0" aria-hidden />
							Evidence is missing.
						</p>
						<p className="text-muted-foreground">
							0% VAT needs a document saying that the goods have left Poland, e.g. a CMR.
						</p>
					</div>
				)}
				{evidence.length > 0 && (
					<ul aria-label="Export evidence" className="divide-y border-y">
						{evidence.map((document) => (
							<li key={document.id} className="flex items-start justify-between gap-3 py-2.5">
								<div className="grid min-w-0 gap-0.5">
									<p className="font-semibold wrap-anywhere">{document.documentNumber}</p>
									<p>
										{EVIDENCE_KIND_NAMES[document.kind]}, <DateText value={document.documentDate} />
									</p>
									<p className="text-sm wrap-anywhere text-muted-foreground">
										Added <DateTimeText value={document.addedAt} /> by {document.addedByName}
									</p>
								</div>
								{canManage && open && (
									<Button
										variant="outline"
										size="sm"
										aria-label={`Remove ${document.documentNumber}`}
										disabled={remove.isPending || outdated}
										aria-busy={remove.isPending && remove.variables.evidenceId === document.id}
										focusableWhenDisabled
										onClick={() => setAsked(document)}
									>
										{remove.isPending && remove.variables.evidenceId === document.id ? (
											<LoaderCircle className="animate-spin" aria-hidden />
										) : (
											<Trash2 aria-hidden />
										)}
										Remove
									</Button>
								)}
							</li>
						))}
					</ul>
				)}
				{canManage && open && (
					<AddEvidenceDialog
						invoice={invoice}
						add={add}
						busy={remove.isPending || outdated}
						onOpen={() => {
							add.reset();
							remove.reset();
						}}
						onRead={async () => {
							const newest = await onRead();
							if (newest?.status === "cancelled") {
								// The window and its button are gone.
								setTimeout(focusContent);
							}
							return newest;
						}}
					/>
				)}
			</div>
			<ConfirmDialog
				open={asked !== undefined}
				title="Remove this evidence?"
				keep="Keep evidence"
				confirm="Remove evidence"
				onKeep={() => setAsked(undefined)}
				onConfirm={() => {
					setAsked(undefined);
					if (asked) {
						add.reset();
						remove.mutate({ evidenceId: asked.id, version }, { onSuccess: focusContent });
					}
				}}
			>
				<p className="wrap-anywhere">
					{asked && `${EVIDENCE_KIND_NAMES[asked.kind]} ${asked.documentNumber}. `}
					To correct a mistake, remove it and add it again.
				</p>
			</ConfirmDialog>
		</Section>
	);
}

/** A cancelled invoice only shows what it already has. */
function needsEvidence({ status, totals, evidence }: InvoiceResponse) {
	const without = status === "draft" || status === "cancelled";
	return (
		evidence.length > 0 ||
		(!without && totals.rates.some(({ taxBasis }) => taxBasis === "intra_eu_supply"))
	);
}
