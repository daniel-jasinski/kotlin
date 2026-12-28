#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 4 || $1 != /* || $3 != /* || $4 != /* || ! -f $1 || ! -d $3 || ! -d $4 ]]; then
    echo "Usage: bash benchmark.sh /absolute/classpath.txt module /absolute/k2-output /absolute/source-root" >&2
    exit 2
fi
source "$(dirname "$0")/build.sh"
deps="backend.jar:frontend.jar:$KOTLIN_CP"
"${compiler[@]}" -Werror -classpath "$deps" "$root"/benchmarks/*.kt -d bench.jar
launch=()
if [[ -n ${CPU:-} ]]; then
    launch=(taskset -c "$CPU")
fi
"${launch[@]}" java "${access[@]}" -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:+UseSerialGC \
    -Xms2g -Xmx5g -Xbatch -XX:CompileThresholdScaling=0.25 -cp "bench.jar:$deps" WholeModuleKt "$@"
