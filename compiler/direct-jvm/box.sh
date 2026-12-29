#!/usr/bin/env bash
# Run upstream box tests through the Kotlin test framework with the direct compiler.
# Arguments are test data paths relative to the checkout, then runner options.
set -euo pipefail
source "$(dirname "$0")/harness.sh"
run_harness DirectBoxRunnerKt box-report.tsv "$root/tests/box/passing.txt" \
    "compiler/testData/codegen/box compiler/testData/codegen/boxJvm compiler/testData/codegen/boxModernJdk compiler/testData/codegen/boxSpec compiler/direct-jvm/testData/box" \
    "$@" --differs "$root/tests/box/differs.txt"
