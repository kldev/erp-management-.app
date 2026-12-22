import { useNavigate } from "@tanstack/react-router";
import { CircleCheck, CircleX, LoaderCircle, Send, Trash2 } from "lucide-react";
import { type ReactNode, useRef, useState } from "react";
import { ApiError } from "#/api/ApiError";
import type { InvoiceResponse, InvoiceStatus } from "#/api/generated/models";
import { isStale } from "#/api/placeErrors";
import { ConfirmDialog } from "#/components/ConfirmDialog";
import { ErrorAlert } from "#/components/ErrorAlert";
import { InvoiceStatusMark } from "#/components/InvoiceStatusMark";
import { MoneyText } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { StaleNotice } from "#/components/StaleNotice";
import { Button } from "#/components/ui/button";
import { dayInPoland } from "#/features/invoices/dueDate";
import { useDeleteInvoice, useMoveInvoice } from "#/features/invoices/invoiceQueries";
import { SentNotice } from "#/features/invoices/SentNotice";
import type { InvoiceMove } from "#/features/invoices/schemas";

type Action = InvoiceMove | "delete";

/** The API can also cancel a draft, but two similar buttons would only make people wonder. */
const ACTIONS: Record<InvoiceStatus, Action[]> = {
	draft: ["send", "delete"],
	sent: ["pay", "cancel"],
	paid: [],
	cancelled: [],
};

type Text = {
	name: string;
	icon: typeof Send;
	question: string;
	effect: ReactNode;
	keep: string;
	ordinary: boolean;
};

/** None of them can be undone, so each asks first. */
function textOf(action: Action, { number, order, buyer, totals }: InvoiceResponse): Text {
	const total = <MoneyText value={totals.gross} />;
	switch (action) {
		case "send":
			return {
				name: "Send invoice",
				icon: Send,
				question: "Send this invoice?",
				effect: (
					<div className="grid gap-2">
						<p className="wrap-anywhere">
							{buyer.name}, {total}
						</p>
						<p>
							It gets the next number and today's date, and its content can no longer change. No
							e-mail goes out: hand the invoice over yourself.
						</p>
					</div>
				),
				keep: "Not yet",
				ordinary: true,
			};
		case "pay":
			return {
				name: "Mark as paid",
				icon: CircleCheck,
				question: `Mark ${number} as paid?`,
				effect: <p>The whole {total} is paid. It cannot be undone or cancelled later.</p>,
				keep: "Not yet",
				ordinary: true,
			};
		case "cancel":
			return {
				name: "Cancel invoice",
				icon: CircleX,
				question: `Cancel ${number}?`,
				effect: (
					<p>
						It keeps its number and cannot be opened again.
						{order && ` ${order.number} can then get another invoice.`}
					</p>
				),
				keep: "Keep invoice",
				ordinary: false,
			};
		case "delete":
			return {
				name: "Delete draft",
				icon: Trash2,
				question: "Delete this draft?",
				effect: (
					<p>
						It cannot be brought back.
						{order && ` ${order.number} can then get another invoice.`}
					</p>
				),
				keep: "Keep draft",
				ordinary: false,
			};
	}
}

type Props = {
	invoice: InvoiceResponse;
	loading: boolean;
	onRead: () => Promise<unknown>;
};

export function InvoiceActions({ invoice, loading, onRead }: Props) {
	const { id, status, version, totals } = invoice;
	const navigate = useNavigate();
	const move = useMoveInvoice(id);
	const remove = useDeleteInvoice(id, invoice.buyer.name, () => navigate({ to: "/invoices" }));
	const [asked, setAsked] = useState<Action>();
	const [expected, setExpected] = useState(totals.gross);
	const state = useRef<HTMLDivElement>(null);
	const error = move.error ?? remove.error;
	const outdated = isOutdated(error);
	const pending = move.isPending || remove.isPending;
	// The pressed button may be gone, and the next one must not be pressed by habit.
	const focusState = () => state.current?.focus();

	const run = (action: Action) => {
		move.reset();
		remove.reset();
		if (action === "delete") {
			remove.mutate(version);
		} else {
			setExpected(totals.gross);
			move.mutate({ move: action, version }, { onSuccess: focusState });
		}
	};

	return (
		<Section title="Status">
			{outdated && (
				<StaleNotice
					typed={false}
					loading={loading}
					onLoad={async () => {
						await onRead();
						move.reset();
						remove.reset();
						focusState();
					}}
				/>
			)}
			{error != null && !outdated && <ErrorAlert error={error} />}
			{move.data?.sent && <SentNotice sent={move.data.sent} expected={expected} />}
			<div ref={state} role="status" tabIndex={-1} className="justify-self-start">
				<InvoiceStatusMark {...invoice} />
			</div>
			{status === "draft" && invoice.dueDate < dayInPoland() && (
				<p className="font-semibold text-pending">
					The due date has passed. Change it before sending.
				</p>
			)}
			{ACTIONS[status].length > 0 && (
				<div className="flex flex-wrap gap-2">
					{ACTIONS[status].map((action) => {
						const { name, icon, question, effect, keep, ordinary } = textOf(action, invoice);
						const running =
							action === "delete"
								? remove.isPending
								: move.isPending && move.variables.move === action;
						const Icon = running ? LoaderCircle : icon;
						return (
							<div key={action}>
								<Button
									variant={ordinary ? "default" : "outline"}
									disabled={pending || outdated}
									aria-busy={running}
									focusableWhenDisabled
									onClick={() => setAsked(action)}
								>
									<Icon className={running ? "animate-spin" : undefined} aria-hidden />
									{name}
								</Button>
								<ConfirmDialog
									open={asked === action}
									title={question}
									keep={keep}
									confirm={name}
									ordinary={ordinary}
									onKeep={() => setAsked(undefined)}
									onConfirm={() => {
										setAsked(undefined);
										run(action);
									}}
								>
									{effect}
								</ConfirmDialog>
							</div>
						);
					})}
				</div>
			)}
		</Section>
	);
}

const OUTDATED = [
	"invoice.not_draft",
	"invoice.not_sent",
	"invoice.already_paid",
	"general.not_found",
];

/** Only what fits the status is offered, so such a refusal means that the status here is old. */
function isOutdated(error: unknown) {
	return isStale(error) || (error instanceof ApiError && OUTDATED.includes(error.code ?? ""));
}
