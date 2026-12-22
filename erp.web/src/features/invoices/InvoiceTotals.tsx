import { Fragment, type ReactNode } from "react";
import type { InvoiceTotalsResponse, VatSumResponse } from "#/api/generated/models";
import { MoneyText } from "#/components/MoneyText";
import { Section } from "#/components/Section";
import { Table } from "#/components/Table";
import { VatRateText } from "#/features/invoices/VatRateText";

type Props = {
	totals: InvoiceTotalsResponse;
	/** The sums the draft would be sent with now, when they are different. */
	expected: InvoiceTotalsResponse | null;
};

/** Sums for each VAT rate and for the whole invoice. All of them come from the server. */
export function InvoiceTotals({ totals: saved, expected }: Props) {
	const totals = expected ?? saved;
	return (
		<Section title="VAT summary">
			{expected && (
				<p className="max-w-160">
					The invoice will be sent with these sums. The lines above still have the VAT from the
					moment the draft was saved.
				</p>
			)}
			<div className="max-w-160">
				{/* Next to the menu the column in PLN fits only on a large screen. */}
				<div className={totals.vatInPln ? "max-lg:hidden" : undefined}>
					<TotalsTable totals={totals} />
				</div>
				<TotalsList totals={totals} />
			</div>
		</Section>
	);
}

const keyOf = ({ vatRate, vatCountry, taxBasis }: VatSumResponse) =>
	`${vatRate} ${vatCountry} ${taxBasis}`;

type Sums = Pick<VatSumResponse, "net" | "vat" | "vatInPln" | "gross">;

/** The VAT is due in PLN, so a sent invoice in another currency shows it in both. */
const columnsOf = ({ net, vat, vatInPln, gross }: Sums) => [
	{ name: "Net", value: net },
	{ name: "VAT", value: vat },
	...(vatInPln ? [{ name: "VAT in PLN", value: vatInPln }] : []),
	{ name: "Gross", value: gross },
];

function TotalsTable({ totals }: { totals: InvoiceTotalsResponse }) {
	return (
		<Table
			label="VAT summary"
			head={["Rate", ...columnsOf(totals).map(({ name }) => ({ name, className: "text-right" }))]}
		>
			{totals.rates.map((rate) => (
				<tr key={keyOf(rate)}>
					<td>
						<VatRateText value={rate.vatRate} basis={rate.taxBasis} />
					</td>
					<SumCells sums={rate} />
				</tr>
			))}
			<tr className="font-semibold">
				<td>Total</td>
				<SumCells sums={totals} />
			</tr>
		</Table>
	);
}

function SumCells({ sums }: { sums: Sums }) {
	return columnsOf(sums).map(({ name, value }) => (
		<td key={name} className="text-right">
			<MoneyText value={value} />
		</td>
	));
}

/** On a phone one amount under another. */
function TotalsList({ totals }: { totals: InvoiceTotalsResponse }) {
	return (
		<ul
			aria-label="VAT summary"
			className={`border-t border-line ${totals.vatInPln ? "lg:hidden" : "md:hidden"}`}
		>
			{totals.rates.map((rate) => (
				<li key={keyOf(rate)} className="border-b py-2.5">
					<SumRows name={<VatRateText value={rate.vatRate} basis={rate.taxBasis} />} sums={rate} />
				</li>
			))}
			<li className="border-b py-2.5 font-semibold">
				<SumRows name="Total" sums={totals} />
			</li>
		</ul>
	);
}

function SumRows({ name, sums }: { name: ReactNode; sums: Sums }) {
	return (
		<div className="flex justify-between gap-x-3">
			<span className="font-semibold">{name}</span>
			<div className="grid grid-cols-[auto_auto] gap-x-3 gap-y-0.5">
				{columnsOf(sums).map(({ name, value }) => (
					<Fragment key={name}>
						<span>{name}</span>
						<span className="text-right">
							<MoneyText value={value} />
						</span>
					</Fragment>
				))}
			</div>
		</div>
	);
}
