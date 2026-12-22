import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import { InvoiceStatusMark } from "#/components/InvoiceStatusMark";

test("an overdue invoice says so in words", () => {
	expect(render(<InvoiceStatusMark status="sent" overdue />)).toContain("Overdue");
	expect(render(<InvoiceStatusMark status="sent" overdue={false} />)).toContain("Sent");
});
