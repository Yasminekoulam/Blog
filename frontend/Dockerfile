# --- Build stage: produce the static Angular build ---
FROM node:22-alpine AS build
WORKDIR /app

# Install deps in their own layer, cached separately from source changes.
# Longer timeout/retries: fine on a normal connection, more forgiving on a
# slow or flaky one (e.g. a first build on modest home hosting).
COPY package.json package-lock.json ./
RUN npm config set fetch-timeout 300000 \
    && npm config set fetch-retries 5 \
    && npm ci

COPY . .
RUN npm run build

# --- Runtime stage: nginx serving the static files, nothing else ---
FROM nginx:alpine
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

HEALTHCHECK --interval=15s --timeout=5s --start-period=15s --retries=5 \
    CMD wget -qO- http://127.0.0.1/ >/dev/null 2>&1 || exit 1
