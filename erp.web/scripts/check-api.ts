// Generates the client again next to the current one and compares them, so an outdated client fails the check.
import { execFileSync } from "node:child_process";
import { readdirSync, readFileSync, rmSync } from "node:fs";
import { join } from "node:path";

const CURRENT = "src/api/generated";
// Beside the current one, because the files import the client by a relative path.
const FRESH = "src/api/generated-check";

function filesOf(directory: string) {
	const names = readdirSync(directory, { recursive: true, withFileTypes: true })
		.filter((entry) => entry.isFile())
		.map((entry) => join(entry.parentPath, entry.name));
	// Git may write other line endings than the generator.
	return new Map(
		names.map((name) => [
			name.slice(directory.length),
			readFileSync(name, "utf8").replaceAll("\r\n", "\n"),
		]),
	);
}

try {
	execFileSync(process.execPath, ["node_modules/orval/dist/bin/orval.mjs"], {
		env: { ...process.env, API_OUTPUT: `./${FRESH}` },
	});
	const current = filesOf(join(CURRENT));
	const fresh = filesOf(join(FRESH));
	const outdated = [...new Set([...current.keys(), ...fresh.keys()])].filter(
		(name) => current.get(name) !== fresh.get(name),
	);
	if (outdated.length > 0) {
		console.error(`The API client is outdated. Run: yarn api:gen\n${outdated.join("\n")}`);
		process.exitCode = 1;
	}
} finally {
	rmSync(FRESH, { recursive: true, force: true });
}
