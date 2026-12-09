#!/bin/sh
set -eu
cd "$(dirname "$0")"
if [ ! -x ./amper ]; then
  ./setup-amper-macos.sh
fi
exec ./amper run "$@"
