#!/usr/bin/env bash
# Validates every main spec and active change strictly: any error or warning fails.
set -euo pipefail
cd "$(dirname "$0")/.."
openspec validate --all --strict --no-interactive
