# Keycloak with the RADIUS plugins of this repository.
#
# Build from the root of the repository, so that the plugins come from the same commit:
#
#   docker build -f docker/Dockerfile -t keycloak-radius-plugin .
#
# The image contains no radius.config and no secret. Mount your own at
# /opt/keycloak/radius-config/radius.config; without it Keycloak does not start.
#
# Both base images are pinned by digest. The Keycloak version here must be the one in the
# root pom.xml; scripts/check-versions.sh checks that.

ARG KEYCLOAK_IMAGE=quay.io/keycloak/keycloak:26.8.4@sha256:d6fa62cdbf02f731d58ecc23d26dc90d3696a7bd839d6452189ad19b454bb165
ARG MAVEN_IMAGE=maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320

# --- 1. the plugin JARs, built from this source tree ---------------------------------------
# JARs are the same on every platform: build them once, on the machine that builds the image
FROM --platform=$BUILDPLATFORM ${MAVEN_IMAGE} AS plugins
WORKDIR /src
COPY pom.xml ./
COPY analyzers ./analyzers
COPY keycloak-plugins ./keycloak-plugins
# Tests and static analysis run in CI before an image is published; here only the JARs are made.
RUN --mount=type=cache,target=/root/.m2 \
    mvn --batch-mode --no-transfer-progress -DskipTests -Dfast-build \
        -pl '!:integration-tests' install \
    && mkdir /providers \
    && for module in radius-plugin rad-sec-plugin mikrotik-radius-plugin cisco-radius-plugin \
                     chillispot-radius-plugin radius-disconnect-plugin proxy-radius-plugin; do \
         cp keycloak-plugins/$module/target/$module-*.jar /providers/ || exit 1; \
       done \
    && rm -f /providers/*-tests.jar /providers/*-sources.jar /providers/*-javadoc.jar \
    && ls -l /providers

# --- 2. Keycloak with the providers registered ("kc.sh build") -----------------------------
FROM ${KEYCLOAK_IMAGE} AS keycloak
COPY --from=plugins --chown=1000:0 /providers/ /opt/keycloak/providers/
ENV KC_HEALTH_ENABLED=true
# an empty directory for radius.config, so that a single file can be mounted or copied into it
RUN /opt/keycloak/bin/kc.sh build && mkdir /opt/keycloak/radius-config

# --- 3. the image ---------------------------------------------------------------------------
FROM ${KEYCLOAK_IMAGE}
COPY --from=keycloak /opt/keycloak/ /opt/keycloak/

LABEL org.opencontainers.image.title="keycloak-radius-plugin" \
      org.opencontainers.image.description="Keycloak with an embedded RADIUS server" \
      org.opencontainers.image.source="https://github.com/hasecon/keycloak-radius-plugin" \
      org.opencontainers.image.licenses="Apache-2.0"

# the same build options as in stage 2, or Keycloak rebuilds itself at every start
ENV KC_HEALTH_ENABLED=true
# the directory that must hold radius.config (mounted read-only)
ENV RADIUS_CONFIG_PATH=/opt/keycloak/radius-config

USER 1000

# 8080/8443 Keycloak, 9000 health and metrics, 1812/1813 RADIUS, 2083 RadSec
EXPOSE 8080 8443 9000 1812/udp 1813/udp 2083

ENTRYPOINT ["/opt/keycloak/bin/kc.sh"]
