# Etapa 1: compila la app de Angular.
FROM node:24-alpine AS compilacion
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npx ng build

# Etapa 2: solo los archivos estáticos, servidos por nginx.
FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=compilacion /app/dist/web/browser /usr/share/nginx/html
EXPOSE 80
# 127.0.0.1 y no localhost: en Alpine, localhost resuelve primero a IPv6 y nginx escucha en IPv4.
HEALTHCHECK --interval=10s --timeout=3s CMD wget -q --spider http://127.0.0.1/ || exit 1
