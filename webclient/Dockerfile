# Image of the web client: the output of `npm run build`, served by nginx as an unprivileged user (E-30, E-35).
# The server address is set when the container starts, never when the image is built (E-33).
# Build and run it as described in docs/configuration/README.md.
FROM nginxinc/nginx-unprivileged:1.30.6-alpine@sha256:f5116ed4606f3eb015dd4a8e28cb9b351476dc0ad4bc6e9f93b19cec130cdf03

USER root
RUN rm -rf /usr/share/nginx/html/* && mkdir /etc/nginx/runtime && chown 101 /etc/nginx/runtime
COPY docker/default.conf /etc/nginx/conf.d/default.conf
COPY docker/security-headers.conf /etc/nginx/security-headers.conf
COPY --chmod=755 docker/40-puffin-runtime-config.sh /docker-entrypoint.d/
COPY dist/webclient/browser/ /usr/share/nginx/html/
USER 101
