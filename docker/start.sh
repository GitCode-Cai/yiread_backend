#!/bin/bash

LOG_DIR="$(cd "$(dirname "$0")" && pwd)/logs"
TS="$(date +%Y%m%d-%H%M%S)"
GC_LOG="$LOG_DIR/gc/gc.log.${TS}"
JAVA_OPTS=(
  # ========== 基础配置 ==========
  "-server"
  "-Xms5500m"
  "-Xmx5500m"

  # ========== G1GC配置 ==========
  "-XX:+UseG1GC"
  "-XX:InitiatingHeapOccupancyPercent=45"
  "-XX:G1HeapRegionSize=8m"
  "-XX:MaxGCPauseMillis=300"
  "-XX:ParallelGCThreads=3"
  "-XX:ConcGCThreads=2"
  "-XX:+ParallelRefProcEnabled"
  "-XX:+UseStringDeduplication"

  # ========== 元空间配置 ==========
  "-XX:MetaspaceSize=256m"
  "-XX:MaxMetaspaceSize=384m"

  # ========== 堆外内存配置 ==========
  "-XX:MaxDirectMemorySize=800m"
  "-XX:SurvivorRatio=10"

  # ========== GC日志配置 ==========
  "-Xlog:gc*,safepoint:file=${GC_LOG}:time,uptime,level,tags:filecount=10,filesize=100M"

  # ========== OOM处理 ==========
  "-XX:+HeapDumpOnOutOfMemoryError"
  "-XX:HeapDumpPath=java.hprof"

  # ========== 系统属性 ==========
  "-Djava.awt.headless=true"
#  "-Dsun.net.client.defaultConnectTimeout=10000"
#  "-Dsun.net.client.defaultReadTimeout=30000"
  "-Dfile.encoding=UTF-8"
)

nginx
java "${JAVA_OPTS[@]}" -jar app.jar
