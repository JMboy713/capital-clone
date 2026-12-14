# 화면이 docs의 PDF를 가져다 쓰므로 빌드 컨텍스트는 저장소 루트다.
FROM node:24-alpine AS build
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY docs ../docs
COPY frontend .
RUN npm run build

FROM nginx:1-alpine
COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/frontend/dist /usr/share/nginx/html
