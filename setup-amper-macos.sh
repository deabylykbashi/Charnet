#!/bin/sh
set -eu
cd "$(dirname "$0")"
if [ ! -x ./amper ]; then
  echo "Installing the Amper wrapper..."
  curl -fsSL -o ./amper https://jb.gg/amper/wrapper.sh
  chmod +x ./amper
fi
echo "Amper is ready. Run: ./amper run"
