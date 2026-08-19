#!/usr/bin/env bash
# Compiles and runs every benchmark. Takes about five minutes, most of it Bench.java
# waiting on pinned carriers — which is the point.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

command -v javac >/dev/null || { echo "javac not found — JDK 21+ required" >&2; exit 1; }
javac -d out src/*.java

hr() { printf '\n%s\n' "────────────────────────────────────────────────────────────"; }

hr; echo "Pin — the JDK's own pinning diagnostic"
java -cp out -Djdk.tracePinnedThreads=short Pin

hr; echo "RealIO — real socket I/O"       ; java -cp out RealIO
hr; echo "Control — pinning vs contention"; java -cp out Control
hr; echo "BlastRadius — effect on unrelated work"; java -cp out BlastRadius
hr; echo "CpuBound — no help for CPU work"; java -cp out CpuBound
hr; echo "Curve — scaling with concurrency"; java -cp out Curve

hr; echo "Knobs — which scheduler property matters"
java -cp out Knobs
java -cp out -Djdk.virtualThreadScheduler.maxPoolSize=64 Knobs
java -cp out -Djdk.virtualThreadScheduler.parallelism=64 Knobs

hr; echo "Bench — the headline four-way (slowest, ~2.5 min)"
java -cp out Bench
