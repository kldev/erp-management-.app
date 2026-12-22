import { readdir, readFile } from "node:fs/promises";
import { join } from "node:path";
import { expect, test } from "@playwright/test";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN, API_URL, WEB_URL } from "../support/settings";

test("only our own pages can call the server", async ({ page, request }) => {
	const screen = new SignInScreen(page);
	await page.goto("/sign-in");
	await page.waitForLoadState("networkidle");
	const sent = page.waitForRequest((call) => call.method() === "POST");
	await screen.signIn(ADMIN);
	const call = await sent;
	expect((await call.response())?.status()).toBeLessThan(300);

	// The same call again, so a refusal below comes only from the changed header.
	const { "content-type": type = "", "x-tsr-serverfn": mark = "", accept = "" } = call.headers();
	const own = {
		"Content-Type": type,
		"X-Tsr-ServerFn": mark,
		Accept: accept,
		Origin: WEB_URL,
		"Sec-Fetch-Site": "same-origin",
	};
	const send = async (headers: Record<string, string>) =>
		(await request.post(call.url(), { headers, data: call.postData() ?? "" })).status();

	expect(await send(own)).toBeLessThan(300);
	expect(await send({ ...own, "Sec-Fetch-Site": "cross-site" })).toBe(403);
	const { "Sec-Fetch-Site": _, ...withoutSite } = own;
	expect(await send({ ...withoutSite, Origin: "https://evil.example" })).toBe(403);
	const { "X-Tsr-ServerFn": __, ...withoutMark } = own;
	expect(await send(withoutMark)).toBe(403);
});

test("the browser does not know the API", async ({ page, context }) => {
	const calls: string[] = [];
	page.on("request", (call) => calls.push(call.url()));
	await page.goto("/");
	await new SignInScreen(page).signIn(ADMIN);
	await expect(page.getByRole("button", { name: "your account" })).toBeVisible();

	expect(calls.filter((url) => !url.startsWith(`${WEB_URL}/`) || url.includes("/api/"))).toEqual(
		[],
	);
	expect((await page.request.get("/api/auth/me")).status()).toBe(404);

	const session = (await context.cookies()).find((cookie) => cookie.name === "erp.session");
	expect(session).toMatchObject({ httpOnly: true, secure: true });
	expect(await (await page.reload())?.text()).not.toContain(session?.value);
});

test("files for the browser do not contain the API", async () => {
	const files = await readdir(".output/public", { recursive: true });
	const scripts = files.filter((file) => file.endsWith(".js"));
	expect(scripts.length).toBeGreaterThan(0);

	for (const file of scripts) {
		const script = await readFile(join(".output/public", file), "utf8");
		expect(script, file).not.toContain("/api/");
		expect(script, file).not.toContain("127.0.0.1:8080");
		expect(script, file).not.toContain(new URL(API_URL).host);
	}
});
