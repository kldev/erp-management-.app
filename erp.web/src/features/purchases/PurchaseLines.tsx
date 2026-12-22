import { Link } from "@tanstack/react-router";
import type { MoneyBody, PurchaseLineResponse, PurchaseResponse } from "#/api/generated/models";
import { ActiveMark } from "#/components/ActiveMark";
import { groupThousands, MoneyText } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { Table } from "#/components/Table";
import { useCan } from "#/features/auth/authQueries";
import { VAT_CATEGORY_NAMES } from "#/texts/catalog";

type LinesProps = {
	lines: PurchaseLineResponse[];
	/** Such a draft cannot be submitted, so the person has to see which product stands in the way. */
	markInactive: boolean;
};

/** Names from the moment the draft was saved. The catalog may already have other ones. */
export function PurchaseLines({ purchase }: { purchase: PurchaseResponse }) {
	const { lines, netTotal, netTotalInPln, status } = purchase;
	const markInactive = status === "draft";
	return (
		<Section title="Products">
			<div>
				<LineTable lines={lines} markInactive={markInactive} />
				<LineCards lines={lines} markInactive={markInactive} />
				<Total name="Net total" value={netTotal} />
				{netTotalInPln && <Total name="Net total in PLN" value={netTotalInPln} />}
			</div>
		</Section>
	);
}

function Total({ name, value }: { name: string; value: MoneyBody }) {
	return (
		<p className="flex justify-between gap-4 py-1 first-of-type:pt-2.5 md:justify-end md:px-2.5">
			<span className="text-muted-foreground">{name}</span>
			<strong>
				<MoneyText value={value} />
			</strong>
		</p>
	);
}

/** Next to the menu there is no room for all columns. */
const FROM_LARGE = "max-lg:hidden";

const COLUMNS = [
	{ name: "SKU", className: FROM_LARGE },
	"Name",
	{ name: "VAT", className: FROM_LARGE },
	{ name: "Quantity", className: "text-right" },
	{ name: "Unit price", className: "text-right" },
	{ name: "Net", className: "text-right" },
];

function LineTable({ lines, markInactive }: LinesProps) {
	return (
		<Table label="Products" head={COLUMNS}>
			{lines.map((line) => (
				<tr key={line.productId} className="align-top">
					<td className={`min-w-36 wrap-anywhere ${FROM_LARGE}`}>{line.sku}</td>
					<td className="w-full wrap-anywhere">
						<ProductName line={line} />
						{markInactive && !line.productActive && (
							<div>
								<ActiveMark active={false} />
							</div>
						)}
					</td>
					<td className={`whitespace-nowrap ${FROM_LARGE}`}>
						{VAT_CATEGORY_NAMES[line.vatCategory]}
					</td>
					<td className="text-right">{groupThousands(String(line.quantity))}</td>
					<td className="text-right">
						<MoneyText value={line.unitCost} />
					</td>
					<td className="text-right">
						<MoneyText value={line.net} />
					</td>
				</tr>
			))}
		</Table>
	);
}

function LineCards({ lines, markInactive }: LinesProps) {
	return (
		<ul aria-label="Products" className="border-t border-line md:hidden">
			{lines.map((line) => (
				<li key={line.productId} className="grid gap-0.5 border-b py-2.5">
					<ProductName line={line} />
					{markInactive && !line.productActive && <ActiveMark active={false} />}
					<span className="wrap-anywhere text-muted-foreground">{line.sku}</span>
					<div className="flex flex-wrap items-start justify-between gap-x-3">
						<span>
							{groupThousands(String(line.quantity))} × <MoneyText value={line.unitCost} />
						</span>
						<span className="ml-auto font-semibold">
							<MoneyText value={line.net} />
						</span>
					</div>
				</li>
			))}
		</ul>
	);
}

function ProductName({ line: { productId, productName } }: { line: PurchaseLineResponse }) {
	const canOpen = useCan("catalog.read");
	return canOpen ? (
		<Link
			to="/products/$productId"
			params={{ productId }}
			className="font-semibold wrap-anywhere text-primary hover:underline"
		>
			{productName}
		</Link>
	) : (
		<span className="font-semibold wrap-anywhere">{productName}</span>
	);
}
