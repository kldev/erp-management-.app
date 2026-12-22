# syntax=docker/dockerfile:1
FROM node:24-slim AS build
WORKDIR /build
ENV COREPACK_ENABLE_DOWNLOAD_PROMPT=0 YARN_ENABLE_TELEMETRY=0
RUN corepack enable
COPY package.json yarn.lock .yarnrc.yml ./
RUN --mount=type=cache,target=/root/.yarn yarn install --immutable
COPY . .
RUN yarn build

FROM node:24-slim
WORKDIR /app
# The build puts the libraries it needs next to the code.
COPY --from=build /build/.output ./
USER node
ENV NODE_ENV=production HOST=0.0.0.0 PORT=3000
EXPOSE 3000
# The image has neither curl nor wget.
HEALTHCHECK --interval=5s --timeout=3s --start-period=30s --start-interval=1s --retries=5 \
    CMD ["node", "-e", "fetch('http://127.0.0.1:3000/sign-in').then(r => process.exit(r.ok ? 0 : 1), () => process.exit(1))"]
CMD ["node", "server/index.mjs"]
