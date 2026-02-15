FROM eclipse-temurin:21-jdk

RUN apt-get update && \
    apt-get install -y nginx curl telnet vim mysql-client && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/*

RUN adduser app && \
    mkdir -p /var/lib/nginx /var/cache/nginx /run/nginx /home/app/logs && \
    chown -R app:app /var/lib/nginx /var/cache/nginx /run/nginx /home/app/logs

USER app
WORKDIR /home/app

COPY nginx.conf /etc/nginx/nginx.conf
COPY start.sh /home/app
COPY application.properties /home/app
COPY app.jar /home/app
COPY app-sources.jar /home/app

ENV JAVA_HOME=/usr/lib/jvm/java-21-openjdk
ENV PATH=$JAVA_HOME/bin:$PATH

EXPOSE 80 443

CMD ["./start.sh"]
