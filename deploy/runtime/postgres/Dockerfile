FROM golang:1.27.4-alpine3.24 AS gosu-builder

# Official gosu 1.20 commit, rebuilt with patched Go rather than its upstream
# prebuilt binary (which still embeds Go 1.24.6). Module checksums use Go sumdb.
RUN CGO_ENABLED=0 GOTOOLCHAIN=local GOBIN=/out \
    go install github.com/tianon/gosu@29b939aa5bd4dc588af765b8248f6e39150d2565

FROM postgres:16.16-alpine3.24

# Preserve the upstream PostgreSQL entrypoint and data layout.
RUN apk upgrade --no-cache
COPY --from=gosu-builder /out/gosu /usr/local/bin/gosu
RUN gosu --version && gosu postgres true
