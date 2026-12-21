import { defineConfig } from "orval";

// The input is the description kept in the repository, so generating needs no running API.
const output = process.env.API_OUTPUT ?? "./src/api/generated";

export default defineConfig({
	erp: {
		input: { target: "../erp.api/openapi.json" },
		output: {
			mode: "tags-split",
			client: "fetch",
			target: `${output}/endpoints`,
			schemas: `${output}/models`,
			clean: true,
			override: {
				mutator: { path: "./src/api/client.ts", name: "request" },
				fetch: { includeHttpResponseReturnType: false },
			},
		},
	},
});
