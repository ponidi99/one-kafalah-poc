# Image frontend – dibangun oleh BuildConfig OpenShift dari hasil `npm run build` (folder dist) + nginx.conf.
# nginx-unprivileged berjalan di port 8080 dan aman untuk UID acak OpenShift.
FROM nginxinc/nginx-unprivileged:1.28-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY dist/ /usr/share/nginx/html/
EXPOSE 8080
