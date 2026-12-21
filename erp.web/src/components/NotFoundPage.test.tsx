import { renderToString } from "react-dom/server";
import { expect, test } from "vitest";
import { NotFoundPage } from "#/components/NotFoundPage";

test("says that the page does not exist", () => {
	expect(renderToString(<NotFoundPage />)).toContain("Page not found");
});
