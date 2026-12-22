import { Link, useNavigate } from "@tanstack/react-router";
import {
	BadgeCheck,
	CircleX,
	LoaderCircle,
	type LucideIcon,
	PackageCheck,
	Pencil,
	Send,
	Trash2,
} from "lucide-react";
import { useRef, useState } from "react";
import {
	Currency,
	type Permission,
	type PurchaseOrderStatus,
	type PurchaseResponse,
} from "#/api/generated/models";
import { ConfirmDialog } from "#/components/ConfirmDialog";
import { ErrorAlert } from "#/components/ErrorAlert";
import { groupThousands } from "#/components/MoneyText";
import { PurchaseStatusMark } from "#/components/PurchaseStatusMark";
import { Section } from "#/components/Section";
import { StaleNotice } from "#/components/StaleNotice";
import { Button, buttonVariants } from "#/components/ui/button";
import { useMe } from "#/features/auth/authQueries";
import { isOutdated } from "#/features/purchases/isOutdated";
import { useDeletePurchase, useMovePurchase } from "#/features/purchases/purchaseQueries";
import type { PurchaseMove } from "#/features/purchases/schemas";
import { refusalText } from "#/texts/refusals";

type Action = PurchaseMove | "delete";

/** The API can also cancel a draft, but two similar buttons would only make people wonder. */
const ACTIONS: Record<PurchaseOrderStatus, Action[]> = {
	draft: ["submit", "delete"],
	submitted: ["approve", "cancel"],
	approved: ["receive", "cancel"],
	received: [],
	cancelled: [],
};

const PERMISSIONS: Record<Action, Permission> = {
	submit: "purchases.manage",
	delete: "purchases.manage",
	approve: "purchases.approve",
	receive: "purchases.receive",
	cancel: "purchases.manage",
};

type Text = {
	name: string;
	icon: LucideIcon;
	question: string;
	effect: string;
	keep: string;
	ordinary: boolean;
};

/** None of them can be undone, so each asks first. */
function textOf(action: Action, purchase: PurchaseResponse): Text {
	const { number, author, needsAnotherApprover, netTotal } = purchase;
	const today = netTotal.currency === Currency.PLN ? "" : " at the exchange rate for today";
	switch (action) {
		case "submit":
			return {
				name: "Submit",
				icon: Send,
				question: `Submit ${number}?`,
				effect: needsAnotherApprover
					? `Its content can no longer change. With such a large amount${today}, someone other than ${author.name} has to approve it.`
					: "Its content can no longer change. Then it waits for an approval.",
				keep: "Not yet",
				ordinary: true,
			};
		case "approve":
			return {
				name: "Approve",
				icon: BadgeCheck,
				question: `Approve ${number}?`,
				effect:
					"The warehouse can then receive the goods. You will be shown as the one who approved.",
				keep: "Not yet",
				ordinary: true,
			};
		case "receive": {
			const pieces = purchase.lines.reduce((sum, { quantity }) => sum + quantity, 0);
			return {
				name: "Receive goods",
				icon: PackageCheck,
				question: `Receive the goods of ${number}?`,
				effect: `${groupThousands(String(pieces))} ${pieces === 1 ? "piece goes" : "pieces go"} into stock. Check that everything has come: a purchase is received as a whole, and it cannot be undone.`,
				keep: "Not yet",
				ordinary: true,
			};
		}
		case "cancel":
			return {
				name: "Cancel purchase",
				icon: CircleX,
				question: `Cancel ${number}?`,
				effect: "Its goods will not be received. A cancelled purchase cannot be opened again.",
				keep: "Keep purchase",
				ordinary: false,
			};
		case "delete":
			return {
				name: "Delete draft",
				icon: Trash2,
				question: `Delete ${number}?`,
				effect: "The draft cannot be brought back, and its number is not used again.",
				keep: "Keep draft",
				ordinary: false,
			};
	}
}

type Props = {
	purchase: PurchaseResponse;
	loading: boolean;
	onRead: () => Promise<unknown>;
};

export function PurchaseActions({ purchase, loading, onRead }: Props) {
	const { id, number, status, version } = purchase;
	const me = useMe();
	const navigate = useNavigate();
	const move = useMovePurchase(id);
	const remove = useDeletePurchase(id, number, () => navigate({ to: "/purchases" }));
	const [asked, setAsked] = useState<Action>();
	const state = useRef<HTMLDivElement>(null);
	const error = move.error ?? remove.error;
	const outdated = isOutdated(error);
	const pending = move.isPending || remove.isPending;
	const allowed = ACTIONS[status].filter((action) => me.permissions.includes(PERMISSIONS[action]));
	const ownLarge = purchase.needsAnotherApprover && purchase.author.id === me.id;
	const actions = allowed.filter((action) => action !== "approve" || !ownLarge);
	const reset = () => {
		move.reset();
		remove.reset();
	};
	// The pressed button may be gone, and the next one must not be pressed by habit.
	const focusState = () => state.current?.focus();

	const run = (action: Action) => {
		reset();
		if (action === "delete") {
			remove.mutate(version);
		} else {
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
			{error != null && !outdated && <ErrorAlert error={error} />}
			<div ref={state} role="status" tabIndex={-1} className="justify-self-start">
				<PurchaseStatusMark status={status} />
			</div>
			{ownLarge && allowed.includes("approve") && (
				<p>{refusalText("purchase_order.author_cannot_approve")}</p>
			)}
			{actions.length > 0 && (
				<div className="flex flex-wrap gap-2">
					{actions.map((action) => {
						const { name, icon, question, effect, keep, ordinary } = textOf(action, purchase);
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
									<p className="wrap-anywhere">{effect}</p>
								</ConfirmDialog>
							</div>
						);
					})}
					{status === "draft" && (
						<Link
							to="/purchases/$purchaseId/edit"
							params={{ purchaseId: id }}
							className={buttonVariants({ variant: "outline" })}
						>
							<Pencil aria-hidden />
							Edit
						</Link>
					)}
				</div>
			)}
		</Section>
	);
}
