// Fails on everything marked as @deprecated in our code. The compiler knows it, but only suggests it in the editor.
import { relative } from "node:path";
import { API } from "typescript/sync";

const api = new API({ cwd: process.cwd() });
try {
	const [project] = api.createSnapshot({ openProjects: ["tsconfig.json"] }).getProjects();
	if (!project) {
		throw new Error("TypeScript has not opened tsconfig.json");
	}
	const uses = project.program
		.getSuggestionDiagnostics()
		.filter((found) => found.reportsDeprecated);
	for (const { fileName = "", startPosition, text } of uses) {
		const { line, character } = startPosition ?? { line: 0, character: 0 };
		console.error(`${relative("", fileName)}:${line + 1}:${character + 1} ${text}`);
	}
	if (uses.length > 0) {
		process.exitCode = 1;
	}
} finally {
	api.close();
}
