#!/bin/sh
# POSIX sh wrapper running the full Pro SLO & runbook validator (SK049-R01 .. SK049-R08)
set -eu

if [ "$#" -lt 1 ]; then
    echo "usage: sh audit-slo.sh <slo.yaml> [runbook.md ...]" >&2
    exit 2
fi

script_dir=$(dirname "$0")
awk -f "$script_dir/audit-slo.awk" "$@"
