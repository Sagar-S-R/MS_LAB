#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

for command in docker minikube kubectl; do
  if ! command -v "$command" >/dev/null 2>&1; then
    echo "Required command not found: $command" >&2
    exit 1
  fi
done

if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi

: "${JWT_SECRET_BASE64:?Set JWT_SECRET_BASE64 in .env before deploying}"
DATABASE_PASSWORD="${DATABASE_PASSWORD:?Set DATABASE_PASSWORD in .env before deploying}"
RABBITMQ_USERNAME="${RABBITMQ_USERNAME:-ticketapp}"
RABBITMQ_PASSWORD="${RABBITMQ_PASSWORD:?Set RABBITMQ_PASSWORD in .env before deploying}"

export JWT_SECRET_BASE64 DATABASE_PASSWORD RABBITMQ_USERNAME RABBITMQ_PASSWORD

if ! minikube status >/dev/null 2>&1; then
  minikube start --driver=docker --memory=6144 --cpus=4 --disk-size=20g --preload=false
fi
kubectl config use-context minikube

kubectl() {
  minikube kubectl -- "$@"
}

kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/configmap.yaml
kubectl create secret generic ticketapp-secrets \
  --namespace ticketapp \
  --from-literal=JWT_SECRET_BASE64="$JWT_SECRET_BASE64" \
  --from-literal=DATABASE_PASSWORD="$DATABASE_PASSWORD" \
  --from-literal=RABBITMQ_USERNAME="$RABBITMQ_USERNAME" \
  --from-literal=RABBITMQ_PASSWORD="$RABBITMQ_PASSWORD" \
  --dry-run=client -o yaml | kubectl apply -f -

for image in postgres:16-alpine mongo:7 rabbitmq:3-management-alpine; do
  minikube image load "$image"
done

kubectl apply -f k8s/data.yaml
for statefulset in user-db event-db booking-db mongodb rabbitmq; do
  kubectl rollout status "statefulset/$statefulset" -n ticketapp --timeout=360s
done

docker build -f user-service/Dockerfile -t ticketapp/user-service:local .
minikube image load ticketapp/user-service:local
docker build -f event-service/Dockerfile -t ticketapp/event-service:local .
minikube image load ticketapp/event-service:local
docker build -f booking-service/Dockerfile -t ticketapp/booking-service:local .
minikube image load ticketapp/booking-service:local
docker build -f notification-service/Dockerfile -t ticketapp/notification-service:local .
minikube image load ticketapp/notification-service:local
docker build -f api-gateway/Dockerfile -t ticketapp/api-gateway:local .
minikube image load ticketapp/api-gateway:local
docker build -f frontend/Dockerfile -t ticketapp/frontend:local .
minikube image load ticketapp/frontend:local

kubectl apply -f k8s/apps.yaml
for deployment in user-service event-service booking-service notification-service api-gateway frontend; do
  kubectl rollout status "deployment/$deployment" -n ticketapp --timeout=360s
done

MINIKUBE_IP="$(minikube ip)"
echo "Frontend:   http://${MINIKUBE_IP}:30000"
echo "API gateway: http://${MINIKUBE_IP}:30080"
echo "Pods:        kubectl get pods -n ticketapp"
