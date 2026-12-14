#!/bin/sh
set -eu
cd "$(dirname "$0")"
make -C aftercut test
make -s -C aftercut demo > aftercut/build/trace.csv
diff -u tracescope/examples/bench.csv aftercut/build/trace.csv
make -C tracescope test
make -s -C tracescope report INPUT=../aftercut/build/trace.csv
