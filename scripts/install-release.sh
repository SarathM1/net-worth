#!/bin/sh
# Build the signed release APK and install it on the connected phone (ADR 0004).
# Signing secrets come from `pass` (you'll get one pinentry prompt for your GPG passphrase).
# The configuration cache is off for this run so the secrets are never cached on disk.
set -e
cd "$(dirname "$0")/.."
./gradlew installRelease --no-configuration-cache "$@"
