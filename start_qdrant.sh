#!/usr/bin/env bash
set -euo pipefail

NAME="qdrant"
IMAGE="qdrant/qdrant:v1.16.2"
HOST_STORAGE="/opt/qdrant/storage"
PORT_HTTP=6333
PORT_GRPC=6334


# 1) 如果容器存在：直接启动 + 补 restart policy
if docker inspect "$NAME" >/dev/null 2>&1; then
  echo "[INFO] Container '$NAME' exists. Starting..."
  docker start "$NAME" >/dev/null || true

  echo "[INFO] Ensure restart policy..."
  docker update --restart unless-stopped "$NAME" >/dev/null || true

  echo "[OK] Done."
  docker ps --filter "name=^/${NAME}$" --format 'table {{.Names}}\t{{.Image}}\t{{.Status}}\t{{.Ports}}'
  exit 0
fi

echo "[INFO] Container '$NAME' not found. Will create it with docker run."

# 2) 防呆：检查端口是否被占用（被占用就退出，不去动别人）
if ss -lnt "( sport = :$PORT_HTTP )" | grep -q LISTEN; then
  echo "[ERROR] Host port $PORT_HTTP is already in use. Not creating container."
  ss -lntp "( sport = :$PORT_HTTP )" || true
  exit 1
fi

if ss -lnt "( sport = :$PORT_GRPC )" | grep -q LISTEN; then
  echo "[ERROR] Host port $PORT_GRPC is already in use. Not creating container."
  ss -lntp "( sport = :$PORT_GRPC )" || true
  exit 1
fi

# 3) 防呆：确认数据目录存在
if [[ ! -d "$HOST_STORAGE" ]]; then
  echo "[ERROR] Host storage dir not found: $HOST_STORAGE"
  echo "Please create it (with correct permissions) before running:"
  echo "  sudo mkdir -p $HOST_STORAGE && sudo chown -R \$(whoami):\$(whoami) $HOST_STORAGE"
  exit 1
fi

# 4) 创建容器
docker run -d \
  --name "$NAME" \
  -p "$PORT_HTTP:$PORT_HTTP" \
  -p "$PORT_GRPC:$PORT_GRPC" \
  -v "$HOST_STORAGE:/qdrant/storage" \
  --restart unless-stopped \
  "$IMAGE" >/dev/null

echo "[OK] Created and started '$NAME'."
docker ps --filter "name=^/${NAME}$" --format 'table {{.Names}}\t{{.Image}}\t{{.Status}}\t{{.Ports}}'

echo "[INFO] Quick check:"
curl -s "http://localhost:${PORT_HTTP}/collections" | head -c 200 || true
echo
