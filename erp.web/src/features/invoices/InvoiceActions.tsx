import { Link, useNavigate } from "@tanstack/react-router";
import { CircleCheck, CircleX, LoaderCircle, Pencil, Send, Trash2 } from "lucide-react";
import { type ReactNode, useRef, useState } from "react";
import type { InvoiceResponse, InvoiceStatus } from "#/api/generated/models";
import { ConfirmDialog } from "#/components/ConfirmDialog";
import { dayInPoland } from "#/components/days";
import { ErrorAlert } from "#/components/ErrorAlert";
import { InvoiceStatusMark } from "#/components/InvoiceStatusMark";
import { MoneyText } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { StaleNotice } from "#/components/StaleNotice";
import { Button, buttonVariants } from "#/components/ui/button";
import { ChangeDueDateDialog } from "#/features/invoices/ChangeDueDateDialog";
import {
	isNotChecked,
	isWaitingForVies,
	useChangeDueDate,
	useDeleteInvoice,
	useMoveInvoice,
} from "#/features/invoices/invoiceQueries";
import { isOutdated } from "#/features/invoices/isOutdated";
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

/** What the invoice has, or a draft would have after sending. */
const grossOf = ({ expectedTotals, totals }: InvoiceResponse) => (expectedTotals ?? totals).gross;

/** None of them can be undone, so each asks first. */
function textOf(action: Action, invoice: InvoiceResponse): Text {
	const { number, order, buyer } = invoice;
	const total = <MoneyText value={grossOf(invoice)} />;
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
	onRead: () => Promise<InvoiceResponse | undefined>;
};

export function InvoiceActions({ invoice, loading, onRead }: Props) {
	const { id, status, version } = invoice;
	const navigate = useNavigate();
	const move = useMoveInvoice(id);
	const remove = useDeleteInvoice(id, invoice.buyer.name, () => navigate({ to: "/invoices" }));
	const dueDate = useChangeDueDate(id);
	const [asked, setAsked] = useState<Action>();
	const [expected, setExpected] = useState(grossOf(invoice));
	const state = useRef<HTMLDivElement>(null);
	const error = move.error ?? remove.error;
	const outdated = isOutdated(error);
	const waiting = isWaitingForVies(invoice);
	const pending = move.isPending || remove.isPending || dueDate.isPending;
	const reset = () => {
		move.reset();
		remove.reset();
		dueDate.reset();
	};
	// The pressed button may be gone, and the next one must not be pressed by habit.
	const focusState = () => state.current?.focus();

	const run = (action: Action) => {
		reset();
		if (action === "delete") {
			remove.mutate(version);
		} else {
			setExpected(grossOf(invoice));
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
						reset();
						focusState();
					}}
				/>
			)}
			{/* The page already says what it waits for. */}
			{error != null && !outdated && !isNotChecked(error) && <ErrorAlert error={error} />}
			{move.data?.sent && <SentNotice sent={move.data.sent} expected={expected} />}
			<p role="status" className="font-medium text-delivered empty:hidden">
				{dueDate.data &&
					dueDate.data.version > dueDate.variables.version &&
					"The due date has been changed."}
			</p>
			<div ref={state} role="status" tabIndex={-1} className="justify-self-start">
				<InvoiceStatusMark {...invoice} />
			</div>
			{status === "draft" && invoice.dueDate < dayInPoland() && (
				<p className="font-semibold text-pending">
					The due date has passed. Change it before sending.
				</p>
			)}
			{waiting && (
				<div className="grid gap-2 text-muted-foreground">
					<p>
						VIES is being asked about the EU VAT number of the customer. The invoice can be sent
						after the answer, and this page shows it by itself.
					</p>
					<p>
						When VIES does not answer, sales can confirm the number on the page of the customer.
					</p>
				</div>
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
									disabled={pending || outdated || (action === "send" && waiting)}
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
					{status === "draft" && !invoice.order && (
						<Link
							to="/invoices/$invoiceId/edit"
							params={{ invoiceId: id }}
							className={buttonVariants({ variant: "outline" })}
						>
							<Pencil aria-hidden />
							Edit
						</Link>
					)}
					{status === "draft" && (
						<ChangeDueDateDialog
							invoice={invoice}
							change={dueDate}
							busy={pending || outdated}
							loading={loading}
							onOpen={reset}
							onRead={async () => {
								const newest = await onRead();
								if (newest && newest.status !== "draft") {
									// The window and its button are gone.
									setTimeout(focusState);
								}
								return newest;
							}}
						/>
					)}
				</div>
			)}
		</Section>
	);
}
