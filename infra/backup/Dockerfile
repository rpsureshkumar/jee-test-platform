FROM postgres:16-alpine
RUN apk add --no-cache age \
 && mkdir -p /backups && chown postgres:postgres /backups && chmod 700 /backups
COPY backup.sh /usr/local/bin/backup.sh
RUN chmod 0755 /usr/local/bin/backup.sh
USER postgres
HEALTHCHECK --interval=60s --timeout=5s --retries=1 CMD [ ! -e /tmp/backup.failed ]
ENTRYPOINT ["/usr/local/bin/backup.sh"]
