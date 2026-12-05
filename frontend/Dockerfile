# =============================================================================
# Devpilot Frontend — Multi-stage Dockerfile
# Stage 1: Build the Vite React application
# =============================================================================
FROM node:20-alpine AS builder

WORKDIR /build

COPY package.json package-lock.json ./
RUN npm ci --omit=dev --no-fund --no-audit

COPY . .
RUN npm run build

# =============================================================================
# Stage 2: Serve static files with nginx
# =============================================================================
FROM nginx:1.27-alpine

WORKDIR /usr/share/nginx/html

# Remove default nginx static assets
RUN rm -rf ./*

# Copy built frontend from builder
COPY --from=builder /build/dist .

# Copy custom nginx config for the frontend
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]