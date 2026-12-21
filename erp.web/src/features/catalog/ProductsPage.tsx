import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { useState } from "react";
import type { CategoryResponse, ProductResponse } from "#/api/generated/models";
import { ActiveMark } from "#/components/ActiveMark";
import { DataState } from "#/components/DataState";
import { ErrorAlert } from "#/components/ErrorAlert";
import { FilterSelect } from "#/components/FilterSelect";
import { MoneyText } from "#/components/MoneyText";
import { Page } from "#/components/Page";
import { Paging } from "#/components/Paging";
import { SearchField } from "#/components/SearchField";
import { StockText } from "#/components/StockText";
import { SuccessAlert } from "#/components/SuccessAlert";
import { Table } from "#/components/Table";
import { Button } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { categoriesQuery, productsQuery } from "#/features/catalog/catalogQueries";
import { type NewProduct, NewProductDialog } from "#/features/catalog/NewProductDialog";
import { type ProductFilters, SEARCH_LENGTH } from "#/features/catalog/schemas";
import { ACTIVE_NAMES } from "#/texts/active";
import { STOCK_NAMES, VAT_CATEGORY_NAMES } from "#/texts/catalog";

type Props = {
	filters: ProductFilters;
	/** Changes some filters and goes to the first page, unless the change names another one. */
	onFilter: (change: ProductFilters, options?: { replace: boolean }) => void;
};

const NO_FILTERS = { search: undefined, category: undefined, status: undefined, stock: undefined };

export function ProductsPage({ filters, onFilter }: Props) {
	const products = useQuery(productsQuery(filters));
	const categories = useQuery(categoriesQuery);
	const canManage = useCan("catalog.manage");
	const [created, setCreated] = useState<NewProduct>();
	const filtered = Object.values(filters).some((value) => value !== undefined);
	return (
		<Page
			title="Products"
			narrow
			actions={
				canManage && (
					<NewProductDialog onOpen={() => setCreated(undefined)} onCreated={setCreated} />
				)
			}
		>
			{created && (
				<SuccessAlert>
					The product <ProductLink id={created.id}>{created.name}</ProductLink> has been created.
				</SuccessAlert>
			)}
			<search className="flex flex-wrap items-center gap-x-4 gap-y-3">
				<SearchField
					label="SKU or name"
					value={filters.search}
					maxLength={SEARCH_LENGTH}
					// One step of the Back button leaves the list, not a letter of the text.
					onSearch={(search) => onFilter({ search }, { replace: true })}
				/>
				<FilterSelect
					label="Category"
					value={filters.category}
					names={categoryNames(categories.data)}
					onChange={(category) => onFilter({ category })}
				/>
				<FilterSelect
					label="Status"
					value={filters.status}
					names={ACTIVE_NAMES}
					onChange={(status) => onFilter({ status })}
				/>
				<FilterSelect
					label="Stock"
					value={filters.stock}
					names={STOCK_NAMES}
					onChange={(stock) => onFilter({ stock })}
				/>
			</search>
			{/* When both have failed, one message is enough. */}
			{categories.error && !products.error && <ErrorAlert error={categories.error} />}
			<div
				aria-busy={products.isPlaceholderData}
				className={products.isPlaceholderData ? "opacity-60" : undefined}
			>
				<DataState
					query={products}
					isEmpty={({ items }) => items.length === 0}
					empty={
						filtered ? (
							<div className="flex flex-wrap items-center gap-x-4 gap-y-3">
								<p>No products match these filters.</p>
								<Button variant="outline" onClick={() => onFilter(NO_FILTERS)}>
									Clear filters
								</Button>
							</div>
						) : (
							"There are no products yet."
						)
					}
				>
					{({ items, hasMore }) => (
						<>
							<ProductTable products={items} />
							<ProductCards products={items} />
							<Paging
								page={filters.page}
								rows={items.length}
								hasMore={hasMore}
								onPage={(page) => onFilter({ page })}
							/>
						</>
					)}
				</DataState>
			</div>
		</Page>
	);
}

/** Also the inactive ones: they may still have products. */
function categoryNames(categories: CategoryResponse[] = []): Record<string, string> {
	return Object.fromEntries(
		categories.map(({ id, name, active }) => [id, active ? name : `${name} (inactive)`]),
	);
}

/** Next to the menu there is no room for all columns. The page of a product has everything. */
const FROM_LARGE = "max-lg:hidden";
const FROM_WIDE = "max-xl:hidden";
const FROM_WIDEST = "max-[90rem]:hidden";

const COLUMNS = [
	"SKU",
	"Name",
	{ name: "Category", className: FROM_WIDE },
	{ name: "Stock", className: "text-right" },
	{ name: "Price", className: `text-right ${FROM_LARGE}` },
	{ name: "Cost", className: `text-right ${FROM_WIDEST}` },
	{ name: "VAT", className: FROM_WIDEST },
	"Status",
];

function ProductTable({ products }: { products: ProductResponse[] }) {
	return (
		<Table label="Products" head={COLUMNS}>
			{products.map((product) => (
				<tr key={product.id}>
					<td className="min-w-36">
						<ProductLink id={product.id}>{product.sku}</ProductLink>
					</td>
					<td className="w-full max-w-0 truncate" title={product.name}>
						{product.name}
					</td>
					<td className={`max-w-48 truncate ${FROM_WIDE}`} title={product.categoryName}>
						{product.categoryName}
					</td>
					<td className="text-right">
						<StockText stock={product.stock} low={product.lowStock} />
					</td>
					<td className={`text-right ${FROM_LARGE}`}>
						<MoneyText value={product.price} />
					</td>
					<td className={`text-right ${FROM_WIDEST}`}>
						<MoneyText value={product.cost} />
					</td>
					<td className={`whitespace-nowrap ${FROM_WIDEST}`}>
						{VAT_CATEGORY_NAMES[product.vatCategory]}
					</td>
					<td>
						<ActiveMark active={product.active} />
					</td>
				</tr>
			))}
		</Table>
	);
}

function ProductCards({ products }: { products: ProductResponse[] }) {
	return (
		<ul aria-label="Products" className="border-t border-line md:hidden">
			{products.map((product) => (
				<li key={product.id} className="grid gap-0.5 border-b py-2.5">
					<div className="flex items-start justify-between gap-3">
						<ProductLink id={product.id}>{product.name}</ProductLink>
						<ActiveMark active={product.active} />
					</div>
					<div className="flex items-start justify-between gap-3">
						<span className="wrap-anywhere text-muted-foreground">{product.sku}</span>
						<MoneyText value={product.price} />
					</div>
					<div className="flex items-start justify-between gap-3">
						<span className="text-muted-foreground">Stock</span>
						<StockText stock={product.stock} low={product.lowStock} />
					</div>
				</li>
			))}
		</ul>
	);
}

function ProductLink({ id, children }: { id: string; children: string }) {
	return (
		<Link
			to="/products/$productId"
			params={{ productId: id }}
			className="font-semibold wrap-anywhere text-primary hover:underline"
		>
			{children}
		</Link>
	);
}
