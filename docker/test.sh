set -e
set +x

cd ..
mvn clean package -DskipTests
cp target/app.jar docker
cd docker
docker build . -t yiread/app-svr --platform=linux/amd64 --pull=false

docker run -it -v ./logs:/home/app/logs yiread/app-svr
