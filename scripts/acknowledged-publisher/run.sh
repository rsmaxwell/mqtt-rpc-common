#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "$0")"
config_dir=$PWD
parent=$(cd ../../.. && pwd)
image=$(docker image inspect eclipse-mosquitto:2 --format '{{.Id}}') || { echo 'Local eclipse-mosquitto:2 image required'; exit 2; }
name="mqtt-rpc-ap-test-$(date -u +%Y%m%d%H%M%S)-$$"
cid=''
cleanup() {
    if [[ -n $cid ]]; then
        docker logs "$cid" > "$parent/mqtt-rpc-common/build/ap-broker.log" 2>&1 || true
        docker rm -f -v "$cid" >/dev/null || echo "Cleanup failed: $cid" >&2
    fi
}
mkdir -p "$parent/mqtt-rpc-common/build"
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
cid=$(docker create --name "$name" --label org.rsmaxwell.mqtt-rpc.test=acknowledged-publisher --publish 127.0.0.1::1883 "$image" mosquitto -c /mosquitto/config/mosquitto.conf)
for f in mosquitto.conf ap.acl; do
    docker cp "$(cygpath -m "$config_dir/$f")" "$cid:/mosquitto/config/$f"
done
docker start "$cid" >/dev/null
binding=$(docker port "$cid" 1883/tcp)
[[ $binding =~ ^127\.0\.0\.1:([0-9]+)$ ]] || { echo "Unexpected binding: $binding"; exit 2; }
port=${BASH_REMATCH[1]}
echo "Broker=$cid image=$image binding=$binding"
ready=false
for ((i=0;i<30;i++)); do
    if docker exec "$cid" mosquitto_pub -h 127.0.0.1 -t diagnostic/ready -m ready -q 1 >/dev/null 2>&1; then ready=true; break; fi
    sleep 1
done
[[ $ready == true ]] || { echo 'Broker not ready'; exit 2; }
cd "$parent"
./gradlew :mqtt-rpc-common:acknowledgedPublisherIntegrationTest --no-daemon "-PmqttTestPort=$port"

# Run the destructive test last, against the container created above only.
./gradlew :mqtt-rpc-common:acknowledgedPublisherConnectionLossTest --no-daemon "-PmqttTestPort=$port" "-PmqttTestContainer=$cid"
