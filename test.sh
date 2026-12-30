#!/bin/bash
# Runs the checks that need no phone.
set -e
cd "$(dirname "$0")"
mkdir -p out/t
javac -d out/t src/app/steel/{Engine,Train,Awards,Dns,Insights,Sched,Fetch}.java test/*.java
java -cp out/t app.steel.T
java -cp out/t app.steel.ModesTest
