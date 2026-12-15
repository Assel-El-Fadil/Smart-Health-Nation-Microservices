FROM node:22-alpine AS build
WORKDIR /app
ARG VITE_G1_PORTAL_URL=http://localhost:5174
ENV VITE_G1_PORTAL_URL=$VITE_G1_PORTAL_URL
COPY package*.json ./
RUN npm install
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]

