# Stage 1: Build the React/Vite Staff Admin app under /staff/
FROM node:22-alpine AS ui-build
WORKDIR /app

# Optional direct backend URL (leave empty to use same-origin /api/v1 via Nginx proxy)
ARG VITE_API_BASE_URL=""
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}

COPY package.json package-lock.json ./
RUN npm ci

COPY . ./
RUN npx vite build --base=/staff/

# Stage 2: Nginx serves landing website at /, React Staff app at /staff/, and proxies /api/v1/ -> ${BACKEND_URL}
FROM nginx:1.27-alpine

# Defaults for local Docker Compose; override on Render via environment variables
ENV PORT=80
ENV BACKEND_URL=http://backend:8080
# Only substitute ${PORT} and ${BACKEND_URL}; leave Nginx variables ($uri, $host, etc.) untouched
ENV NGINX_ENVSUBST_FILTER="^(PORT|BACKEND_URL)$"

COPY nginx.conf /etc/nginx/templates/default.conf.template

# Landing website (static HTML + logo + optional images)
COPY landing/ /usr/share/nginx/html/

# React Staff Admin frontend
COPY --from=ui-build /app/dist/ /usr/share/nginx/html/staff/

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
  CMD sh -c 'wget -qO- http://127.0.0.1:${PORT}/healthz >/dev/null || exit 1'
