#!/usr/bin/env bash
# Give upstream diagnostics tests to the direct compiler and ask K2 about every module it accepts.
# Arguments are test data paths relative to the checkout, then runner options.
set -euo pipefail
source "$(dirname "$0")/harness.sh"
run_harness DirectSoundnessRunnerKt soundness-report.tsv "$root/tests/soundness/known-defects.txt" \
    "compiler/testData/diagnostics/tests compiler/testData/diagnostics/testsWithStdLib compiler/direct-jvm/testData/soundness" "$@"
