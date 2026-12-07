FROM chrislusf/seaweedfs:4.56

# Upstream application is current; install the Alpine security fixes released
# since the upstream image was built. CI scans this final image.
RUN apk upgrade --no-cache
