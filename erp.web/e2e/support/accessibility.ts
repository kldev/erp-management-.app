import { AxeBuilder } from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";

/** Runs the tests on a computer and on a phone. */
export function onEachDevice(tests: (width: number) => void) {
	for (const [device, width] of [
		["a computer", 1440],
		["a phone", 360],
	] as const) {
		test.describe(`on ${device}`, () => {
			test.use({ viewport: { width, height: 760 }, reducedMotion: "reduce" });
			tests(width);
		});
	}
}

/** Overlays are drawn outside the landmarks on purpose: focus moves into them by itself. */
export async function check(page: Page, name: string, overlay: boolean | "choices" = false) {
	await test.step(name, async () => {
		const axe = new AxeBuilder({ page }).disableRules([
			...(overlay ? ["region"] : []),
			// Open choices hide the rest of the page from a screen reader, and leaving the field closes them.
			...(overlay === "choices" ? ["aria-hidden-focus", "page-has-heading-one"] : []),
		]);
		const { violations } = await axe.analyze();
		const found = violations.map(({ id, nodes }) => `${id}: ${nodes.map((node) => node.html)}`);
		expect.soft(found, name).toEqual([]);

		const overflow = await page.evaluate(
			() => document.documentElement.scrollWidth - document.documentElement.clientWidth,
		);
		expect.soft(overflow, `${name} does not scroll sideways`).toBeLessThanOrEqual(0);
	});
}
