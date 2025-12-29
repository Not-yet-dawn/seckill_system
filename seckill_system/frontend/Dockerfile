# build stage
FROM node:22-alpine as build-stage
WORKDIR /app
COPY package*.json ./
RUN npm install
COPY . .
RUN npm run build

# production stage
FROM nginx:1.28.0-alpine as production-stage
COPY --from=build-stage /app/dist /usr/share/nginx/html
# 我们将通过 docker-compose 挂载 nginx 配置，所以这里不需要 COPY
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
