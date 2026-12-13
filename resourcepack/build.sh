#!/usr/bin/env sh
# Build the distributable GrassRPG resource pack zip. Delegates to build.py (portable; no zip CLI needed).
# Usage: sh resourcepack/build.sh [output.zip]
exec python "$(cd "$(dirname "$0")" && pwd)/build.py" "$@"
