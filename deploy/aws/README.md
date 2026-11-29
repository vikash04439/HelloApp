<!-- Author: vikash.k.prasad -->

# Deploying HelloApp to AWS Free Tier (EC2 + Docker Compose)

This guide deploys the two **HelloApp** microservices to a single **EC2 t3.micro** instance
(Free Tier eligible) with Docker Compose:

- `helloapp-gui` — Thymeleaf UI + BFF proxy, **public** on host port **80** (→ container 8080)
- `helloapp-api` — Employee REST API, **private** (internal only, container 8081)

Only the GUI is exposed to the internet; the GUI reaches the API over the internal Docker
network. The images are built **locally** and shipped to the instance, so the tiny micro
instance never has to run a heavy Maven build.

```
Local machine                             AWS (us-east-1)
+-----------------+   scp tar + yml   +---------------------------------+
| docker build x2 | ----------------> | EC2 t3.micro (AL2023)           |
| docker save tar |                   |  docker load + docker compose   |
| provision/deploy|   aws cli / ssh   |  gui 80->8080  <->  api :8081   |
+-----------------+ ----------------> +---------------------------------+
```

## Prerequisites

| Tool            | Check                     | Status on your machine |
|-----------------|---------------------------|------------------------|
| AWS CLI v2      | `aws --version`           | ✅ installed           |
| Docker Desktop  | `docker --version`        | ✅ installed (must be **running**) |
| OpenSSH client  | `ssh -V`                  | Built into Windows 10/11 |
| AWS account     | Free Tier, billing set up | ✅ ready               |

## Step 1 — Configure AWS credentials (one time)

Create an IAM user (or use IAM Identity Center) with programmatic access and the
`AmazonEC2FullAccess` policy, then run:

```powershell
aws configure
```

Enter your **Access Key ID**, **Secret Access Key**, default region (e.g. `us-east-1`),
and output format `json`. Verify:

```powershell
aws sts get-caller-identity
```

> ⚠️ Never commit your access keys. `aws configure` stores them in `%USERPROFILE%\.aws\`.

## Step 2 — Provision the EC2 instance

```powershell
cd deploy\aws
.\provision-ec2.ps1
```

This creates a key pair (`helloapp-key.pem`), a security group (SSH from **your IP**
only, HTTP 80 open to the world), and launches the instance. Docker, the Docker Compose
v2 plugin, and a 4 GB swap file are installed automatically via user-data. Details are
saved to `instance-state.json`.

Optional parameters: `-Region`, `-InstanceType`, `-KeyName`, `-SgName`, `-InstanceName`.

## Step 3 — Provision the Amazon RDS for MySQL database

```powershell
.\provision-rds.ps1 -MasterPassword '<choose-a-strong-password>'
```

This creates an RDS security group (`helloapp-rds-sg`) that allows MySQL (3306) **only from
the EC2 instance's security group**, then launches a `db.t3.micro` MySQL instance (database
`helloapp_prod`, not publicly accessible). The endpoint and non-secret details are saved to
`rds-state.json`. **The master password is never stored or committed** — keep it safe; you
need it again in the next step.

Optional parameters: `-Region`, `-DbInstanceId`, `-DbName`, `-MasterUsername`,
`-DbInstanceClass`, `-EngineVersion`.

## Step 4 — Build and deploy the app

```powershell
.\deploy-app.ps1 -DbPassword '<the-rds-master-password>'
```

This builds **both** Docker images locally, exports them to a single tar, generates a
runtime `.env` from `rds-state.json` + the DB password, copies the tar, `.env`, and
`docker-compose.prod.yml` to the instance, and starts the stack with
`docker compose up -d`:

- `helloapp-gui` — host **80** → container 8080 (`SPRING` default profile), persistent `gui-logs` volume
- `helloapp-api` — **internal only** (not exposed), `SPRING_PROFILES_ACTIVE=prod`, connected to
  **Amazon RDS for MySQL** via the injected `SPRING_DATASOURCE_*` env vars, reached by the GUI
  at `http://helloapp-api:8081`

On success it prints your public URL.

- App:       `http://<public-ip>/`
- Employees: `http://<public-ip>/employees` — login **partner / partner123**

To redeploy after code changes, just run `.\deploy-app.ps1 -DbPassword '<...>'` again.

## Step 5 — Tear down (stop all charges)

```powershell
.\teardown-rds.ps1    # deletes the RDS instance + RDS security group
.\teardown-ec2.ps1    # terminates the EC2 instance, SG, and key pair
```

Run both whenever you're done to avoid consuming Free-Tier hours. Pass
`.\teardown-rds.ps1 -FinalSnapshot` if you want a final DB snapshot kept.

## Production profile

The **API** runs under `src/main/resources/application-prod.properties` (in the
`helloapp-api` module):

- Port **8081** (internal only — not published to the host)
- **Amazon RDS for MySQL** database (`MySQLDialect`, `ddl-auto=update`). Connection values
  come from env vars (`SPRING_DATASOURCE_URL/USERNAME/PASSWORD`) injected via the deploy-time
  `.env` — **no endpoint or credentials live in the repo**.
- **H2 console disabled** (never expose a DB console on the public internet)
- INFO-level logging under `/app/logs` (`api-logs` volume)

The **GUI** uses its default profile and is configured only via the `API_BASE_URL`
environment variable (set to `http://helloapp-api:8081` in `docker-compose.prod.yml`).

Each JVM is capped (`-Xmx384m` api, `-Xmx256m` gui) so both fit on a 1 GB instance
alongside the 4 GB swap file. If the instance is unstable under load, bump
`provision-ec2.ps1 -InstanceType t3.small` (not Free Tier).

## Security notes

- SSH (port 22) is restricted to the public IP detected when you provisioned. If your IP
  changes, re-run provisioning (it reconciles the rule).
- Only the GUI (port 80) is internet-facing; the **API is private** on the internal Docker
  network (no host port), so the Employee endpoints can't be hit directly from outside.
- `helloapp-key.pem` and `instance-state.json` are **git-ignored** — a private SSH key must
  never be committed. Keep the `.pem` safe; anyone with it can SSH to your instance.
- The app still uses the basic credentials `partner / partner123`. **Change these before any
  real-world use** (GUI + API must match: `spring.security.user.*` in both modules).
- HTTP only (no TLS). For a real deployment, put the GUI behind an ALB + ACM certificate or a
  reverse proxy (nginx/Caddy) with a certificate.

## Troubleshooting

| Symptom | Fix |
|---------|-----|
| `AWS credentials not configured` | Run `aws configure` (Step 1). |
| `docker build failed` | Ensure Docker Desktop is running. |
| scp/ssh `Permission denied` | The script locks down the `.pem`; ensure you're the file owner. |
| HTTP check not 200 | Two JVMs take ~60s; check `ssh -i helloapp-key.pem ec2-user@<ip> 'docker compose -f docker-compose.prod.yml logs --tail=50'`. |
| Only the GUI loads, employees list empty | The GUI can't reach the API; check `docker compose -f docker-compose.prod.yml ps` and the `helloapp-api` health. |
| Instance "not ready" loop | user-data (Docker + Compose install) can take 1-2 min after boot; the script retries for 5 min. |
