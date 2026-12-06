# Notes API

Small HTTP notes service using the JDK HTTP server.

## What it does
- `GET /` - greeting
- `GET /healthz` - health check, returns `ok`
- `POST /notes` - body is the note text, returns the created note as JSON
- `GET /notes` - list of all notes (in memory)
- `GET /metrics` - Prometheus request counters and latency histograms

## How to run

Install a JDK (11 or newer) and Maven 3.9+. Maven downloads the Prometheus
client on the first build.

```bash
scripts/run.sh
```
## Port
Taken from the `PORT` environment variable, default **8080**:
`PORT=9000 scripts/run.sh`

## How to test
```bash
scripts/test.sh
```
Prints `TESTS: n/n` and exits 0 on success. CI uses JDK 21.

## Week 11 · Terraform and Ansible

With Terraform 1.10+ and Docker running, bring up the published Notes API image.
Port 18080 keeps the Terraform container separate from the monitoring stack.

```bash
terraform -chdir=infra init
terraform -chdir=infra plan -var host_port=18080
terraform -chdir=infra apply -var host_port=18080
curl "$(terraform -chdir=infra output -raw healthz_url)"
terraform -chdir=infra destroy -var host_port=18080
```

With Ansible Core on Linux, macOS or WSL, run the playbook twice. The second run
reports `changed=0`. The check-mode command previews the port change.

```bash
ansible-playbook -i ansible/inventory.ini ansible/site.yml
ansible-playbook -i ansible/inventory.ini ansible/site.yml
ansible-playbook -i ansible/inventory.ini ansible/site.yml --check --diff -e app_port=9090
```

## Week 12 · Metrics and dashboard

Docker Compose builds the API and downloads Prometheus and Grafana.

```bash
docker compose -f monitoring/compose.yaml up -d --build
for i in $(seq 1 60); do curl -fsS http://localhost:8080/healthz >/dev/null; sleep 1; done
curl -fsS http://localhost:8080/metrics
```

Check that the `app` target is **UP** in [Prometheus](http://localhost:9090/targets).
Open [Notes API — RED](http://localhost:3000/d/notes-api-red) in Grafana to see
request rate, 5xx share, p95 latency and availability. Stop the stack with
`docker compose -f monitoring/compose.yaml down`.

The **M6** pull request check builds the current image and runs both course
markers. For a Kubernetes rollout, update the pinned image in
`k8s/deployment.yaml` to the full SHA of a published M6 image after CI has
pushed it to GHCR. The Pod annotations point Prometheus at `/metrics` on 8080.

## Rollback

Argo CD deploys what is on the `main` branch, from the `k8s` folder.
To roll back, undo the commit that deployed the bad version, with a new commit:

    git log --oneline -- k8s/deployment.yaml
    git revert <commit>
    git push

Argo CD deploys the previous version within three minutes. Do not use
`kubectl rollout undo`: self-heal would put the bad version back.
