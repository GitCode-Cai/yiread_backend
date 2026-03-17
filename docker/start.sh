#!/bin/bash

LOG_DIR="$(cd "$(dirname "$0")" && pwd)/gclogs"
TS="$(date +%Y%m%d-%H%M%S)"
GC_LOG="$LOG_DIR/gc.log.${TS}"
JAVA_OPTS=(
  "-server"
  "-Xms5500m"
  "-Xmx5500m"

  "-XX:+UseG1GC"
  "-XX:InitiatingHeapOccupancyPercent=45"
  "-XX:G1HeapRegionSize=8m"
  "-XX:MaxGCPauseMillis=300"
  "-XX:ParallelGCThreads=3"
  "-XX:ConcGCThreads=2"
  "-XX:+ParallelRefProcEnabled"
  "-XX:+UseStringDeduplication"

  "-XX:MetaspaceSize=256m"
  "-XX:MaxMetaspaceSize=384m"

  "-XX:MaxDirectMemorySize=800m"
  "-XX:SurvivorRatio=10"

  "-Xlog:gc*,safepoint:file=${GC_LOG}:time,uptime,level,tags:filecount=10,filesize=100M"

  "-XX:+HeapDumpOnOutOfMemoryError"
  "-XX:HeapDumpPath=java.hprof"

  "-Djava.awt.headless=true"
  "-Dfile.encoding=UTF-8"
)

nginx
java "${JAVA_OPTS[@]}" -jar app.jar
