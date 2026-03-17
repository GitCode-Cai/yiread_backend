#!/bin/sh

PID_FILE="app.pid"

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

rm ./app.jar
curl -o app.jar "https://yiread.lon1.cdn.digitaloceanspaces.com/artifact/app.jar"

nohup java -jar app.jar --spring.profiles.active=test &
NEW_PID=$!

echo $NEW_PID > "$PID_FILE"
echo "Started new process (PID: $NEW_PID)"

sleep 1
tail -f nohup.out