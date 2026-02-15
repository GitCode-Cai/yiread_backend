#!/bin/sh

podman stop app-svr
podman rm app-svr
podman pull docker.yiread.tech/yiread/app-svr
podman run -d \
           --name app-svr \
           --restart=unless-stopped \
		   --network yiread-network
           -p 8080:8080 \
           -p 8443:8443 \
           -v /home/app/app-svr/logs:/home/app/logs \
           docker.yiread.tech/yiread/app-svr
podman logs -f app-svr
