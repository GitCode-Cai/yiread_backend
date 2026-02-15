#!/bin/sh

mvn clean package -DskipTests
scp target/app.jar app@test-api.yiread-app.cn:~

