# Frontend estático (HTML + CSS + JS puro) servido pelo nginx.
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY index.html /usr/share/nginx/html/
COPY admin /usr/share/nginx/html/admin
COPY proprietario /usr/share/nginx/html/proprietario
COPY css /usr/share/nginx/html/css
COPY js /usr/share/nginx/html/js
EXPOSE 80
