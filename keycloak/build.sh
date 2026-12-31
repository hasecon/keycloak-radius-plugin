#!/usr/bin/env bash
set -e

# Quick build of the plugins (no tests, no static analysis) and of the development distribution.
cd ..
./mvnw clean install -DskipTests -Dfast-build -Pdistribution
