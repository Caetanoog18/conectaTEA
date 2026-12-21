FROM node:24-alpine AS build

WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY . .

RUN npm run build -- --configuration production \
    && test -f dist/frontend/browser/index.html


FROM nginx:stable-alpine

COPY security-headers.conf /etc/nginx/security-headers.conf
RUN echo 'proxy_set_header X-Forwarded-Proto $scheme;' > /etc/nginx/proto.conf
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser/ /usr/share/nginx/html/

EXPOSE 80
