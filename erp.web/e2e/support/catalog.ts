import { randomUUID } from "node:crypto";
import type {
	AdjustStockRequest,
	CategoryResponse,
	ChangeProductRequest,
	CreateCategoryRequest,
	CreatedResponse,
	CreateProductRequest,
	ProductResponse,
	RenameCategoryRequest,
} from "../../src/api/generated/models";
import { send, signIn } from "./accounts";
import { ADMIN, API_URL } from "./settings";

type NewCategory = { name: string; inactive?: boolean };

/** All tests share one catalog, so every name must be unique. */
export async function addCategory({ name, inactive }: NewCategory) {
	const admin = await signIn(ADMIN);
	const category: CreateCategoryRequest = { name };
	const response = await send(admin, "POST", "/api/categories", category);
	const { id, version }: CreatedResponse = await response.json();
	const deactivate = () => send(admin, "POST", `/api/categories/${id}/deactivate`, { version });
	if (inactive) {
		await deactivate();
	}
	return { id, name, deactivate };
}

type NewProduct = {
	name: string;
	category: { id: string };
	sku?: string;
	price?: string;
	inactive?: boolean;
	stock?: number;
};

export async function addProduct({ name, category, inactive, stock, ...given }: NewProduct) {
	const { sku = `T-${randomUUID()}`, price = "129.99" } = given;
	const admin = await signIn(ADMIN);
	const product: CreateProductRequest = {
		sku,
		name,
		description: "",
		categoryId: category.id,
		price: { amount: price, currency: "PLN" },
		cost: { amount: "80.00", currency: "PLN" },
		vatCategory: "standard",
		lowStockThreshold: 20,
	};
	const response = await send(admin, "POST", "/api/products", product);
	const { id, version }: CreatedResponse = await response.json();
	if (inactive) {
		await send(admin, "POST", `/api/products/${id}/deactivate`, { version });
	}
	if (stock) {
		await adjustStock({ id }, stock, "Opening stock");
	}
	return { id, sku, name };
}

export async function adjustStock({ id }: { id: string }, change: number, reason: string) {
	const adjustment: AdjustStockRequest = { change, reason };
	await send(await signIn(ADMIN), "POST", `/api/stock/${id}/adjustments`, adjustment);
}

/** Somebody else changes the name. */
export async function renameCategory({ id }: { id: string }, name: string) {
	const admin = await signIn(ADMIN);
	const found = await fetch(`${API_URL}/api/categories`, { headers: { Cookie: admin } });
	const categories: CategoryResponse[] = await found.json();
	const category = categories.find((other) => other.id === id);
	if (!category) {
		throw new Error(`There is no category ${id}`);
	}
	const change: RenameCategoryRequest = { name, version: category.version };
	await send(admin, "PUT", `/api/categories/${id}`, change);
}

/** Somebody else changes some of the data. */
export async function changeProduct({ id }: { id: string }, data: Partial<ChangeProductRequest>) {
	const admin = await signIn(ADMIN);
	const found = await fetch(`${API_URL}/api/products/${id}`, { headers: { Cookie: admin } });
	const product: ProductResponse = await found.json();
	const { sku, name, description, categoryId, price, cost, vatCategory } = product;
	const { lowStockThreshold, version } = product;
	const change: ChangeProductRequest = {
		...{ sku, name, description, categoryId, price, cost, vatCategory, lowStockThreshold, version },
		...data,
	};
	await send(admin, "PUT", `/api/products/${id}`, change);
}

export async function deactivateProduct({ id }: { id: string }) {
	const admin = await signIn(ADMIN);
	const found = await fetch(`${API_URL}/api/products/${id}`, { headers: { Cookie: admin } });
	const { version }: ProductResponse = await found.json();
	await send(admin, "POST", `/api/products/${id}/deactivate`, { version });
}
