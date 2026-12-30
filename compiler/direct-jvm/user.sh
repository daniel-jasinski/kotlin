#!/usr/bin/env bash
# Compile the libraries of upstream box tests with K2 and their users with the direct compiler, then run them.
# Arguments are test data paths relative to the checkout, then runner options.
set -euo pipefail
source "$(dirname "$0")/harness.sh"
run_harness DirectBoxRunnerKt user-report.tsv "$root/tests/box/user.txt" \
    "compiler/testData/codegen/box compiler/testData/codegen/boxInline compiler/direct-jvm/testData/box" \
    "$@" --user --differs "$root/tests/box/user-differs.txt"
