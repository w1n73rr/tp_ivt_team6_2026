FROM postgres:16.16-alpine3.24

# Keep PostgreSQL 16 and its entrypoint/data layout; update OS packages and
# replace the old Go runtime embedded in the upstream privilege helper.
ARG TARGETARCH
RUN set -eux; \
    apk upgrade --no-cache; \
    case "$TARGETARCH" in \
      amd64) checksum=b1892636c281590f34bc63c1118f058cd9de66c4ea463772e3909672d8b302ac ;; \
      arm64) checksum=c216cb762520edb5ab0acb21cb9bc4bcc5f1544d365e8952a21514f04ea233ee ;; \
      *) echo 'Supported architectures: amd64, arm64' >&2; exit 1 ;; \
    esac; \
    wget -O /usr/local/bin/gosu "https://github.com/tianon/gosu/releases/download/1.20/gosu-$TARGETARCH"; \
    echo "$checksum  /usr/local/bin/gosu" | sha256sum -c -; \
    chmod +x /usr/local/bin/gosu; \
    gosu --version; \
    gosu postgres true
