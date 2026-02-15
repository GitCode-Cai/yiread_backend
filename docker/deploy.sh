set -e
set +x

cd ..
mvn clean package -DskipTests
cp target/app.jar docker
cp target/app-sources.jar docker
cd docker
docker build . -t yiread/app-svr --platform=linux/amd64 --pull=false
now=`date +%Y%m%d-%H%M%S`
docker login docker.yiread.tech
docker tag yiread/app-svr docker.yiread.tech/yiread/app-svr:$now
docker tag yiread/app-svr docker.yiread.tech/yiread/app-svr
docker push docker.yiread.tech/yiread/app-svr:$now
docker push docker.yiread.tech/yiread/app-svr
