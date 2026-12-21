import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import { StockText } from "#/components/StockText";

test("says in words that the stock is low", () => {
	expect(render(<StockText stock={3} low />)).toContain("Low");
	expect(render(<StockText stock={12500} low={false} />)).toMatch(/^(?!.*Low).*12,500/);
});
