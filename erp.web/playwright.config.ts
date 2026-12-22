import { defineConfig, devices } from "@playwright/test";
import { ADMIN, API_URL, FAKES_URL, WEB_URL } from "./e2e/support/settings";

const maven = process.platform === "win32" ? ".\\mvnw.cmd" : "./mvnw";

export default defineConfig({
	testDir: "e2e",
	fullyParallel: true,
	forbidOnly: !!process.env.CI,
	reporter: process.env.CI ? [["list"], ["html", { open: "never" }]] : "list",
	timeout: 20_000,
	use: { baseURL: WEB_URL, actionTimeout: 5_000, trace: "retain-on-failure" },
	projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
	// Started one after another, so the API finds the exchange rate at its first try.
	webServer: [
		{
			name: "fakes",
			command: `${maven} -q -B spring-boot:run`,
			cwd: "../fakes",
			url: `${FAKES_URL}/health`,
			timeout: 180_000,
			env: { FAKES_PORT: new URL(FAKES_URL).port },
		},
		{
			name: "api",
			command: `${maven} -q -B spring-boot:test-run -Dspring-boot.run.main-class=erp.E2eApplication`,
			cwd: "../erp.api",
			url: `${API_URL}/actuator/health/readiness`,
			timeout: 180_000,
			env: {
				API_PORT: new URL(API_URL).port,
				ERP_PUBLIC_ORIGIN: WEB_URL,
				ERP_NBP_URL: `${FAKES_URL}/nbp`,
				ERP_VIES_URL: `${FAKES_URL}/vies`,
				ERP_ADMIN_EMAIL: ADMIN.email,
				ERP_ADMIN_PASSWORD: ADMIN.password,
			},
		},
		{
			name: "web",
			command: "node .output/server/index.mjs",
			url: `${WEB_URL}/sign-in`,
			env: { PORT: new URL(WEB_URL).port, ERP_API_URL: API_URL },
		},
	],
});
