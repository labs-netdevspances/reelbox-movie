# 2. Deploying ReelBox to AWS

This guide puts ReelBox on the internet with its data in **Amazon RDS for MySQL**. You can run the app in one of two
ways:

| | Option 1: EC2 + RDS | Option 2: Elastic Beanstalk + RDS |
|---|---|---|
| What you do | Set up a Linux server yourself: Java, a service, nginx | Upload the jar; Beanstalk creates and runs the servers |
| You learn | Linux, systemd, reverse proxies, security groups | Managed platforms, environments, rolling deployments |
| Deploying a new version | Copy the jar, restart the service | Upload the jar in the console |
| Scaling and load balancer | You build them | A setting |
| Time to first deploy | about 45 minutes | about 30 minutes |

Both options use the same database setup (Part A), so do Part A first, then **one** of the options. Doing Option 1
first and Option 2 later is a good way to see what Beanstalk automates.

**Before you start**
- Build the jar and try production mode: [1. Building ReelBox](01-build.md). You need
  `target/movie-rental-1.0.0.jar`, or the same file downloaded from the repository's
  [Releases page](https://github.com/labs-netdevspances/reelbox-movie/releases). Wherever this guide says
  `target/movie-rental-1.0.0.jar`, use the path and version of the jar you have.
- An AWS account, signed in to the [AWS console](https://console.aws.amazon.com/).
- Pick **one region** (top-right of the console, for example *US East (N. Virginia) us-east-1*) and use it for
  everything. Resources in different regions can't see each other.

> **AWS Academy Learner Lab:** you can't create IAM roles there. Wherever this guide asks for a role, choose
> `LabRole`, and for an EC2 instance profile choose `LabInstanceProfile`.

> **Cost:** everything here can run on free-tier sizes (`t3.micro`, `db.t4g.micro`) if your account is eligible, but
> public IPv4 addresses and load balancers are billed. Follow [Clean up](#clean-up) when you're done.

---

## How it fits together

**Option 1: EC2 + RDS**

```
                 reelbox-web-sg                                        reelbox-db-sg
             ┌──────────────────────────────────────────┐          ┌──────────────────┐
Browser ───▶ │ EC2 (Amazon Linux 2023)                  │          │ RDS for MySQL    │
  http :80   │   nginx :80  ──▶  java -jar reelbox.jar  │ ───────▶ │ database         │
             │                  (systemd service :8080) │   3306   │ reelbox_java     │
             └──────────────────────────────────────────┘          └──────────────────┘
```

**Option 2: Elastic Beanstalk + RDS**

```
             Elastic Beanstalk environment (reelbox-eb-sg)                     reelbox-db-sg
             ┌──────────────────────────────────────────────────────┐        ┌──────────────────┐
Browser ───▶ │ (load balancer)  ──▶  EC2: nginx ──▶ your jar :5000  │ ─────▶ │ RDS for MySQL    │
             │  Beanstalk creates, monitors and replaces these      │  3306  │ reelbox_java     │
             └──────────────────────────────────────────────────────┘        └──────────────────┘
```

The database is **not reachable from the internet**. Only servers carrying the app's security group can connect to it
on port 3306. On first start the app's **Flyway** migrations create the tables, and the sample catalog is loaded.

---

## Part A: Security groups and the database (both options)

### A1. Create the security groups

A security group is a firewall around a resource. You'll create three. In the console go to **EC2 → Network &
Security → Security Groups → Create security group**, keep the **default VPC** each time, and create them in this order:

| Name | Inbound rules | Used by |
|---|---|---|
| `reelbox-web-sg` | **SSH** (22) from **My IP**; **HTTP** (80) from **Anywhere-IPv4** | Option 1's EC2 server |
| `reelbox-eb-sg` | **none** | Option 2's Beanstalk servers (it only identifies them to the database) |
| `reelbox-db-sg` | **MYSQL/Aurora** (3306) from source `reelbox-web-sg`; a second rule **MYSQL/Aurora** (3306) from source `reelbox-eb-sg` | The RDS database |

For the `reelbox-db-sg` rules, type `sg-` or the group name in the **Source** box and pick the group. Leave the
outbound rules as they are.

> Why reference security groups instead of IP addresses? Servers get new IPs when they're replaced (Beanstalk does
> that all the time). "Anything carrying `reelbox-web-sg`" keeps working.

### A2. Create the RDS database

Go to **RDS → Databases → Create database** and choose:

| Setting | Value |
|---|---|
| Creation method | **Full configuration** (called *Standard create* in some consoles) |
| Engine | **MySQL**, version **8.4** (any 8.0 or 8.4 release works) |
| Template | **Free tier** (or *Sandbox* / *Dev/Test*) |
| DB instance identifier | `reelbox-db` |
| Master username | `admin` |
| Credentials management | **Self managed**, then type a strong master password and **write it down** |
| Instance class | `db.t4g.micro` (or `db.t3.micro`) |
| Storage | 20 GiB, General Purpose SSD; you can turn off storage autoscaling |
| Compute resource | **Don't connect to an EC2 compute resource** |
| VPC | the **default VPC** |
| Public access | **No** |
| VPC security group | **Choose existing**: `reelbox-db-sg`. Remove `default`. |
| Additional configuration → Initial database name | `reelbox_java` |

Choose **Create database**. It takes 5 to 15 minutes to become **Available**.

> Pick **Self managed** credentials. With *Managed in AWS Secrets Manager*, RDS rotates the password automatically
> and the app, which reads the password from an environment variable, would lose access.

### A3. Note the endpoint

When the status is **Available**, open `reelbox-db`. On the **Connectivity & security** tab, copy the **Endpoint**,
something like:

```
reelbox-db.abc123xyz.us-east-1.rds.amazonaws.com
```

This is your `MYSQL_HOST`. Keep these together for the next part:

```
MYSQL_HOST      = <the endpoint>
MYSQL_USER      = admin
MYSQL_PASSWORD  = <the master password>
```

Now do **Option 1** or **Option 2**.

---

## Option 1: EC2 + RDS

### 1.1 Launch the server

**EC2 → Instances → Launch instances**:

| Setting | Value |
|---|---|
| Name | `reelbox-web` |
| AMI | **Amazon Linux 2023**, 64-bit (x86) |
| Instance type | `t3.micro` |
| Key pair | **Create new key pair**: name `reelbox-key`, type RSA, format `.pem`. The file downloads once; keep it safe. |
| Network settings | default VPC, **Auto-assign public IP: Enable**, **Select existing security group**: `reelbox-web-sg` |
| Storage | the default 8 GiB is enough |

Choose **Launch instance**, open the instance, and copy its **Public IPv4 address**.

### 1.2 Connect to it

From the folder where you saved the key:

```bash
chmod 400 reelbox-key.pem                       # macOS / Linux only; ssh refuses keys others can read
ssh -i reelbox-key.pem ec2-user@<PUBLIC-IP>
```

Or, in the console, select the instance and choose **Connect → EC2 Instance Connect → Connect** for a terminal in the
browser.

All commands from here to step 1.7 run **on the server**.

### 1.3 Install Java, nginx and a MySQL client

```bash
sudo dnf install -y java-21-amazon-corretto-headless nginx mariadb105 nano openssl
java -version          # should print 21
```

`mariadb105` gives you the `mysql` command, which is fully compatible with MySQL. Check that the server can reach the
database before going further:

```bash
mysql -h <MYSQL_HOST> -u admin -p -e "select version();"
```

Enter the master password. You should see a version like `8.4.x`. If the command hangs and then times out, the
security groups are wrong: check that `reelbox-db-sg` allows 3306 from `reelbox-web-sg`, and that the instance
carries `reelbox-web-sg`.

### 1.4 Upload the jar

On **your computer**, in the project folder:

```bash
scp -i reelbox-key.pem target/movie-rental-1.0.0.jar ec2-user@<PUBLIC-IP>:~
```

Back **on the server**, create a dedicated user for the app and put the jar in its folder:

```bash
sudo useradd --system --home-dir /opt/reelbox --shell /sbin/nologin reelbox
sudo mkdir -p /opt/reelbox
sudo mv ~/movie-rental-1.0.0.jar /opt/reelbox/reelbox.jar
sudo chown -R reelbox:reelbox /opt/reelbox
```

The app runs as `reelbox`, not as `root` or `ec2-user`, so a bug in the app can't take over the server. The jar is
renamed `reelbox.jar` so the service definition never has to change between versions.

### 1.5 Store the settings

Generate a secret key and copy the output:

```bash
openssl rand -base64 48
```

Create the settings file:

```bash
sudo mkdir -p /etc/reelbox
sudo nano /etc/reelbox/reelbox.env
```

Paste this, fill in your values, then save with `Ctrl+O`, `Enter`, and exit with `Ctrl+X`:

```ini
SPRING_PROFILES_ACTIVE=prod,mysql
SECRET_KEY=<paste the openssl output>
MYSQL_HOST=<your RDS endpoint>
MYSQL_USER=admin
MYSQL_PASSWORD=<the master password>
ADMIN_EMAIL=<your email>
ADMIN_PASSWORD=<a password of 12+ characters for the ReelBox admin>
# The site is plain http for now. Remove this line once you add HTTPS (step 1.9).
SESSION_COOKIE_SECURE=false
```

Lock the file down, since it holds passwords:

```bash
sudo chmod 600 /etc/reelbox/reelbox.env
```

### 1.6 Run the app as a service

A **systemd service** starts the app when the server boots and restarts it if it crashes. Create it:

```bash
sudo nano /etc/systemd/system/reelbox.service
```

```ini
[Unit]
Description=ReelBox movie rental
After=network-online.target
Wants=network-online.target

[Service]
User=reelbox
WorkingDirectory=/opt/reelbox
EnvironmentFile=/etc/reelbox/reelbox.env
ExecStart=/usr/bin/java -Xmx512m -jar /opt/reelbox/reelbox.jar
# Java exits with 143 when systemd stops it; that's a normal stop, not a failure
SuccessExitStatus=143
Restart=on-failure
RestartSec=10

[Install]
WantedBy=multi-user.target
```

`-Xmx512m` caps the app's memory so it fits on a 1 GB `t3.micro` next to nginx.

Start it and watch the log:

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now reelbox
sudo journalctl -u reelbox -f
```

Wait for these lines (about 20 seconds), then press `Ctrl+C` to stop watching. The app keeps running.

```
Successfully applied 1 migration to schema `reelbox_java`, now at version v1
Started ReelBoxApplication in ... seconds
Seeded 22 movies, 52 actors, 20 directors, 13 genres
Admin account <your email> created.
```

Check it from the server itself:

```bash
curl http://localhost:8080/healthz          # {"status":"ok"}
```

### 1.7 Put nginx in front

The app listens on port 8080. **nginx** takes the public port 80 and passes requests to it. That's the usual setup:
nginx can later handle HTTPS, and the app never needs root privileges.

```bash
sudo nano /etc/nginx/conf.d/reelbox.conf
```

```nginx
server {
    # default_server: answer requests for the server's IP address, instead of nginx's built-in welcome site
    listen 80 default_server;
    listen [::]:80 default_server;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host              $host;
        proxy_set_header X-Real-IP         $remote_addr;
        proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

The `X-Forwarded-*` headers tell the app the visitor's real address and whether they used http or https. The app
trusts them in production mode.

```bash
sudo nginx -t                               # "syntax is ok" and "test is successful"
sudo systemctl enable --now nginx
```

### 1.8 Open it

Browse to `http://<PUBLIC-IP>` (http, not https). Log in with your `ADMIN_EMAIL` and `ADMIN_PASSWORD`. There are no
demo accounts in production mode.

Now remove the admin password from the server. The account is stored in the database, so it isn't needed anymore:

```bash
sudo nano /etc/reelbox/reelbox.env          # delete the ADMIN_PASSWORD line
sudo systemctl restart reelbox
```

> If you see the **nginx welcome page** instead of ReelBox, the two `default_server` lines are missing from
> `reelbox.conf`. Add them, then run `sudo nginx -t && sudo systemctl reload nginx`.

> The public IP changes if you **stop and start** the instance (a reboot keeps it). To keep a fixed address, allocate
> an **Elastic IP** (EC2 → Elastic IPs) and associate it with the instance.

### 1.9 Optional: HTTPS

HTTPS needs a domain name you control. Two common ways:

- **Certbot on the server:** point your domain's DNS `A` record at the Elastic IP, add an **HTTPS** (443) inbound
  rule to `reelbox-web-sg`, install Certbot following [certbot.eff.org](https://certbot.eff.org/) (choose *nginx* and
  your OS), and run `sudo certbot --nginx -d your.domain.com`.
- **Application Load Balancer with an ACM certificate:** request a free certificate in **AWS Certificate Manager**,
  create an ALB with an HTTPS listener that forwards to the instance on port 80, and use `/healthz` as the target
  group's health check.

Then delete `SESSION_COOKIE_SECURE=false` from `/etc/reelbox/reelbox.env` and run `sudo systemctl restart reelbox`, so
login cookies only travel over HTTPS.

### 1.10 Deploy a new version

On your computer: `mvn clean package`, then:

```bash
scp -i reelbox-key.pem target/movie-rental-1.0.0.jar ec2-user@<PUBLIC-IP>:~
```

On the server:

```bash
sudo cp /opt/reelbox/reelbox.jar /opt/reelbox/reelbox-previous.jar      # keep the old version for a rollback
sudo mv ~/movie-rental-1.0.0.jar /opt/reelbox/reelbox.jar
sudo chown reelbox:reelbox /opt/reelbox/reelbox.jar
sudo systemctl restart reelbox
sudo journalctl -u reelbox -f
```

If the new version adds a migration (`V2__....sql`), Flyway applies it on startup. To roll back, copy
`reelbox-previous.jar` over `reelbox.jar` and restart. Note that rolling back the code doesn't undo a migration.

**Useful commands**

| Command | What it does |
|---|---|
| `sudo systemctl status reelbox` | Is it running? Last log lines |
| `sudo journalctl -u reelbox -n 200` | Last 200 log lines |
| `sudo systemctl restart reelbox` | Restart after changing the jar or settings |
| `sudo tail -f /var/log/nginx/error.log` | nginx errors, such as a 502 |

---

## Option 2: Elastic Beanstalk + RDS

Elastic Beanstalk runs your jar on EC2 instances it creates and manages for you. It installs Java, puts nginx in
front, watches the app's health and replaces broken instances. You'll create one **application** (`reelbox`) with one
**environment** (`reelbox-env`).

### 2.1 Choose the platform and upload the jar

**Elastic Beanstalk → Create application** (or *Create environment*).

**Step 1: Configure environment**

| Setting | Value |
|---|---|
| Environment tier | **Web server environment** |
| Application name | `reelbox` |
| Environment name | `reelbox-env` |
| Platform type | **Managed platform** |
| Platform | **Java** |
| Platform branch | **Corretto 21 running on 64bit Amazon Linux 2023** |
| Application code | **Upload your code**, version label `v1`, **Local file**: `target/movie-rental-1.0.0.jar` |
| Presets | **Single instance (free tier eligible)** |

> **Single instance** is one server with a public address and no load balancer: cheapest, plain http.
> **High availability** adds an Application Load Balancer and several instances: needed for HTTPS
> (see [2.6](#26-optional-https)) and costs more.

You upload the jar alone. Beanstalk runs it with `java -jar`; settings come from environment properties (step 2.4).

**Step 2: Configure service access**

| Setting | Value |
|---|---|
| Service role | **Create and use new service role** (`aws-elasticbeanstalk-service-role`), or use the existing one |
| EC2 key pair | optional; pick `reelbox-key` if you want SSH access |
| EC2 instance profile | `aws-elasticbeanstalk-ec2-role` |

If the instance-profile list is empty, create the role in a new tab: **IAM → Roles → Create role → AWS service → EC2**,
attach the policies `AWSElasticBeanstalkWebTier`, `AWSElasticBeanstalkWorkerTier` and
`AWSElasticBeanstalkMulticontainerDocker`, name it `aws-elasticbeanstalk-ec2-role`, then refresh the list.
(AWS Academy: `LabRole` and `LabInstanceProfile`.)

### 2.2 Network: same VPC as the database

**Step 3: Set up networking, database, and tags**

| Setting | Value |
|---|---|
| VPC | the **default VPC** (the database's VPC) |
| Public IP address | **Activated** |
| Instance subnets | select all of them |
| Database | leave **off** |

> Why not let Beanstalk create the database? A database created *inside* the environment is deleted when the
> environment is terminated. Your separate `reelbox-db` survives rebuilding or replacing the environment, which is
> what you want for data.

### 2.3 Instances: attach the database security group

**Step 4: Configure instance traffic and scaling**

| Setting | Value |
|---|---|
| EC2 security groups | also select **`reelbox-eb-sg`** (keep any group Beanstalk selected) |
| Instance types | `t3.micro` (remove the others for the cheapest option) |

`reelbox-eb-sg` is what lets these instances through `reelbox-db-sg` to the database.

### 2.4 Settings: environment properties

**Step 5: Configure updates, monitoring, and logging.** Health reporting: **Enhanced**. Scroll to **Environment
properties** and add:

| Name | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod,mysql` |
| `SECRET_KEY` | output of `openssl rand -base64 48` (run it on your computer) |
| `MYSQL_HOST` | your RDS endpoint |
| `MYSQL_USER` | `admin` |
| `MYSQL_PASSWORD` | the master password |
| `ADMIN_EMAIL` | your email |
| `ADMIN_PASSWORD` | a password of 12+ characters for the ReelBox admin |
| `SERVER_PORT` | `5000` |
| `SESSION_COOKIE_SECURE` | `false` (the single-instance site is plain http) |

> **`SERVER_PORT=5000` matters.** Beanstalk's nginx sends traffic to port 5000, but ReelBox listens on 8080 unless
> told otherwise. Without it every page is a **502 Bad Gateway**. The console sometimes adds `SERVER_PORT` already:
> keep it at 5000.

Anyone with access to the console can read these values. That's fine for a class; in a real company you'd keep the
passwords in AWS Secrets Manager or Parameter Store.

**Step 6: Review**, then **Submit**.

### 2.5 Open it

Creating the environment takes 5 to 10 minutes. When **Health** turns **Ok** (green), click the **Domain** link, such
as `http://reelbox-env.eba-abc123.us-east-1.elasticbeanstalk.com`. Log in with your `ADMIN_EMAIL` and
`ADMIN_PASSWORD`.

Then remove the admin password: **Configuration → Updates, monitoring, and logging → Edit**, delete the
`ADMIN_PASSWORD` property, **Apply**. The environment restarts the app with the new settings.

**Logs:** **Logs → Request logs → Last 100 lines**. The app's own output is in the `web.stdout.log` section. Look for
`Started ReelBoxApplication`, or for the error that stopped it.

### 2.6 Optional: HTTPS

HTTPS needs a domain name and a load balancer:

1. In **AWS Certificate Manager** (same region), request a public certificate for your domain and validate it through
   DNS.
2. In the environment, **Configuration → Instance traffic and scaling → Edit**: switch the environment type to
   **Load balanced** (Application Load Balancer). Under **Listeners**, add port **443**, protocol **HTTPS**, with your
   certificate. Under **Processes**, set the **health check path** to `/healthz`.
3. Point your domain at the environment with a DNS `CNAME` record (or a Route 53 alias).
4. Delete the `SESSION_COOKIE_SECURE` property, so login cookies only travel over HTTPS.

`/healthz` returns 200 only when the app can reach the database, so the load balancer stops sending visitors to an
instance that has lost its database connection.

### 2.7 Deploy a new version

Build with `mvn clean package`, then on the environment page choose **Upload and deploy**, pick the new jar and give
it a new version label (`v2`, `v3`, …). Beanstalk keeps every version under **Application versions**. To roll back,
select an older one and choose **Deploy**. Note that rolling back the code doesn't undo a database migration.

> **Going further:** the [EB CLI](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/eb-cli3.html) does the same
> from the terminal (`eb init`, `eb create`, `eb deploy`), and is the usual next step towards automated deployments.

---

## Check your deployment

- [ ] The site opens and shows 22 movies.
- [ ] You can log in as your admin and open **Admin**.
- [ ] You can register a customer, rent a movie and see it under **My rentals**.
- [ ] `http://<your-site>/healthz` shows `{"status":"ok"}`.
- [ ] `ADMIN_PASSWORD` has been removed from the settings.
- [ ] The RDS database shows **Publicly accessible: No**.
- [ ] Restart the app (Option 1: `sudo systemctl restart reelbox`; Option 2: **Actions → Restart app server(s)**):
  your rental is still there, because the data lives in RDS, not on the server.

---

## Troubleshooting

| What you see | Likely cause | Fix |
|---|---|---|
| Log: `Communications link failure` | The app can't reach RDS | Check `MYSQL_HOST`, that RDS is *Available*, and that `reelbox-db-sg` allows 3306 from the app's security group |
| Log: `Access denied for user 'admin'` | Wrong database login | Check `MYSQL_USER` / `MYSQL_PASSWORD` |
| Log: `Refusing to start in production: SECRET_KEY …` | Missing or short secret | Set `SECRET_KEY` to the output of `openssl rand -base64 48` |
| Log: `ADMIN_PASSWORD must be at least 12 characters` | Weak admin password | Use a longer one |
| **502 Bad Gateway** | nginx is up, the app isn't, or it's on another port | Option 1: `sudo systemctl status reelbox`, port 8080. Option 2: `SERVER_PORT=5000`, check `web.stdout.log` |
| Log in, land back on the login page | Secure cookies on a plain-http site | Set `SESSION_COOKIE_SECURE=false`, or set up HTTPS |
| Browser times out | No route to the server | Use `http://`, not `https://`; check port 80 is open in `reelbox-web-sg` |
| Beanstalk health **Severe** or **Degraded** | The app failed to start | **Logs → Last 100 lines**, read `web.stdout.log` |
| Log: `Validate failed: Migrations have failed validation` | A migration that already ran was edited | Restore the original file and put the change in a new `V…` migration |
| App killed or very slow on `t3.micro` | Out of memory | Keep `-Xmx512m` (Option 1), or use `t3.small` |

---

## Clean up

AWS bills resources while they exist, even when nobody visits the site. Delete them in this order:

1. **Option 2:** Elastic Beanstalk → environment `reelbox-env` → **Actions → Terminate environment**. Then delete the
   `reelbox` application.
2. **Option 1:** EC2 → **Terminate** `reelbox-web`. If you allocated an Elastic IP, **release** it (an unused Elastic
   IP is billed).
3. RDS → `reelbox-db` → **Actions → Delete**. Choose whether to keep a final snapshot (snapshots are billed too).
4. EC2 → Security Groups: delete `reelbox-db-sg`, then `reelbox-web-sg` and `reelbox-eb-sg`. Then delete the
   `reelbox-key` key pair.
