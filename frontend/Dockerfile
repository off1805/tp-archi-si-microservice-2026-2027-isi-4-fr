# syntax=docker/dockerfile:1.7
# ---------------------------------------------------------------------------
# Client Web Angular — construit en fichiers statiques, servis par nginx.
# Aucun rendu côté serveur : nginx ne fait que livrer la SPA et relayer
# /api/** vers la passerelle (api-gateway:8080).
# ---------------------------------------------------------------------------

# --- Étape 1 : build Angular -------------------------------------------------
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
RUN npx ng build --configuration production

# --- Étape 2 : nginx ---------------------------------------------------------
FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=10s --timeout=3s --retries=6 CMD wget -qO- http://127.0.0.1/ >/dev/null || exit 1
