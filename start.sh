#!/bin/sh

PID_FILE="app.pid"

# 如果存在 PID 文件，读取并杀死旧的进程
if [ -f "$PID_FILE" ]; then
    OLD_PID=$(cat "$PID_FILE")
    if kill -0 $OLD_PID 2>/dev/null; then
        echo "Killing old process (PID: $OLD_PID)"
        kill -9 $OLD_PID 2>/dev/null
        sleep 2
    else
        echo "Old process (PID: $OLD_PID) is not running"
    fi
fi

# 下载 app.jar
rm ./app.jar
curl -o app.jar "https://yiread.lon1.cdn.digitaloceanspaces.com/artifact/app.jar"

# 启动新的进程
nohup java -jar app.jar --spring.profiles.active=test &
NEW_PID=$!

# 保存新的 PID 到文件
echo $NEW_PID > "$PID_FILE"
echo "Started new process (PID: $NEW_PID)"

# 等待日志文件创建
sleep 1
tail -f nohup.out