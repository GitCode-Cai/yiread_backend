#!/bin/sh

ssh -L 3306:localhost:3306 \
	-L 5005:localhost:5005 \
	-L 6333:localhost:6333 \
	-L 6334:localhost:6334 \
	-L 6379:localhost:6379 \
	-L 9003:localhost:9003 \
	-L 9004:localhost:9004 \
	app@test-api.yiread-app.cn \
   	-N
