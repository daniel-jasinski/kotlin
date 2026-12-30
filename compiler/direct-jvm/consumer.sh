#!/usr/bin/env bash
# Compile the libraries of upstream box tests with the direct compiler and their users with K2, then run them.
# Arguments are test data paths relative to the checkout, then runner options.
set -euo pipefail
source "$(dirname "$0")/harness.sh"
run_harness DirectBoxRunnerKt consumer-report.tsv "$root/tests/box/consumer.txt" \
    "compiler/testData/codegen/box compiler/testData/codegen/boxInline compiler/direct-jvm/testData/box" \
    "$@" --consumer --differs "$root/tests/box/differs.txt"
