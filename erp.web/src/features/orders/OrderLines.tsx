import { Link } from "@tanstack/react-router";
import type { MoneyBody, OrderLineResponse } from "#/api/generated/models";
import { groupThousands, MoneyText } from "#/components/MoneyText";
import { PercentText } from "#/components/PercentText";
import { Section } from "#/components/Section";
import { Table } from "#/components/Table";
import { useCan } from "#/features/auth/authQueries";
import { VAT_CATEGORY_NAMES } from "#/texts/catalog";

type Props = { lines: OrderLineResponse[]; netTotal: MoneyBody };

/** Names and prices from the moment of the order. The catalog may already have other ones. */
export function OrderLines({ lines, netTotal }: Props) {
	return (
		<Section title="Products">
			<div>
				<LineTable lines={lines} />
				<LineCards lines={lines} />
				<p className="flex justify-between gap-4 py-2.5 md:justify-end md:px-2.5">
					<span className="text-muted-foreground">Net total</span>
					<strong>
						<MoneyText value={netTotal} />
					</strong>
				</p>
			</div>
		</Section>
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
	{ name: "Discount", className: "text-right" },
	{ name: "Net", className: "text-right" },
];

function LineTable({ lines }: { lines: OrderLineResponse[] }) {
	return (
		<Table label="Products" head={COLUMNS}>
			{lines.map((line) => (
				<tr key={line.productId} className="align-top">
					<td className={`min-w-36 wrap-anywhere ${FROM_LARGE}`}>{line.sku}</td>
					<td className="w-full wrap-anywhere">
						<ProductName line={line} />
					</td>
					<td className={`whitespace-nowrap ${FROM_LARGE}`}>
						{VAT_CATEGORY_NAMES[line.vatCategory]}
					</td>
					<td className="text-right">{groupThousands(String(line.quantity))}</td>
					<td className="text-right">
						<MoneyText value={line.unitPrice} />
					</td>
					<td className="text-right">
						<PercentText value={line.discount} />
					</td>
					<td className="text-right">
						<MoneyText value={line.net} />
					</td>
				</tr>
			))}
		</Table>
	);
}

function LineCards({ lines }: { lines: OrderLineResponse[] }) {
	return (
		<ul aria-label="Products" className="border-t border-line md:hidden">
			{lines.map((line) => (
				<li key={line.productId} className="grid gap-0.5 border-b py-2.5">
					<ProductName line={line} />
					<span className="wrap-anywhere text-muted-foreground">{line.sku}</span>
					<div className="flex flex-wrap items-start justify-between gap-x-3">
						<span>
							{groupThousands(String(line.quantity))} × <MoneyText value={line.unitPrice} />
						</span>
						<span className="ml-auto font-semibold">
							<MoneyText value={line.net} />
						</span>
					</div>
					{Number(line.discount) > 0 && (
						<span className="text-muted-foreground">
							Discount <PercentText value={line.discount} />
						</span>
					)}
				</li>
			))}
		</ul>
	);
}

function ProductName({ line: { productId, productName } }: { line: OrderLineResponse }) {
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
