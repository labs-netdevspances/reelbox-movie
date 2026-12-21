# 1. Building ReelBox

This guide takes you from the source code to a single file, `movie-rental-1.0.0.jar`, that you can run on any machine
with Java 21. The [AWS deployment guide](02-deploy-aws.md) deploys that file.

**You will:** install the tools, run the app on your computer, run the tests, build the jar, and try the jar in
production mode before you put it on AWS.

> **Only want to deploy?** A tested jar is published for every version on the repository's
> [Releases page](https://github.com/labs-netdevspances/reelbox-movie/releases). Download `movie-rental-<version>.jar`,
> install Java 21 (Step 1, no Maven needed), and go to Step 7, using the downloaded file instead of
> `target/movie-rental-1.0.0.jar`. Build it yourself when you change the code.

---

## How a Spring Boot app is built

ReelBox is a Spring Boot application. Maven reads `pom.xml`, downloads the libraries the app needs, compiles the Java
code, runs the tests and packages everything into one **executable jar** (a "fat jar"):

```
target/movie-rental-1.0.0.jar
  ├── your compiled classes          com/reelbox/...
  ├── templates, CSS, posters        src/main/resources
  ├── database migrations            db/migration/V1__initial_schema.sql
  └── every library                  Spring, Hibernate, Flyway, MySQL and H2 drivers, Tomcat web server
```

The web server (Tomcat) is inside the jar, so you don't install Tomcat on the server: you run `java -jar` and the app
is listening. The same jar runs on Windows, macOS, Linux, Intel or ARM.

---

## Step 1: Install the tools

| Tool | Version | Check with |
|---|---|---|
| Java JDK | 21 or newer | `java -version` |
| Maven | 3.9 or newer | `mvn -version` |
| Git | any | `git --version` |

Any JDK 21 distribution works. Amazon Corretto 21 is a good choice because it's the one AWS uses:

- **macOS:** `brew install --cask corretto@21` and `brew install maven`
- **Windows:** install [Corretto 21](https://docs.aws.amazon.com/corretto/latest/corretto-21-ug/downloads-list.html)
  and [Maven](https://maven.apache.org/download.cgi), then add Maven's `bin` folder to `PATH`
- **Linux (Amazon Linux 2023):** `sudo dnf install -y java-21-amazon-corretto-devel maven`
- **Linux (Ubuntu):** `sudo apt install -y openjdk-21-jdk maven`

`mvn -version` prints the Java version Maven uses. It must say 21 or newer. If it shows an older one, set `JAVA_HOME`
to your JDK 21 folder.

---

## Step 2: Get the code

```bash
git clone https://github.com/labs-netdevspances/reelbox-movie.git
cd reelbox-movie
```

---

## Step 3: Run it on your computer

```bash
mvn spring-boot:run
```

The first run downloads the libraries (a few minutes). When you see `Started ReelBoxApplication`, open
<http://localhost:8080> and log in with a demo account:

| Role | Email | Password |
|---|---|---|
| Admin | admin@example.com | Admin123! |
| Customer | jane@example.com | Customer123! |

Locally the app uses **H2**, a database that runs inside the app and saves its data in `./data/`. Nothing to install.
Stop the app with `Ctrl+C`. To start again with fresh sample data, stop it and delete the `data` folder.

---

## Step 4: Run the tests

```bash
mvn test
```

Expect `Tests run: 31, Failures: 0, Errors: 0` and `BUILD SUCCESS`. The tests use their own in-memory databases, so they
don't touch your `./data` folder. Run them after every change, before you deploy.

---

## Step 5: Build the jar

```bash
mvn clean package
```

- `clean` deletes the old `target/` folder, so nothing stale ends up in the jar.
- `package` compiles, **runs the tests again**, and builds the jar. If a test fails, no jar is built. That's on purpose:
  a broken build never reaches the server.

The result is `target/movie-rental-1.0.0.jar` (about 64 MB, mostly the posters and libraries).

> To build without running the tests, for example when you only changed some text:
> `mvn clean package -DskipTests`. Don't make it a habit.

The `1.0.0` comes from `<version>` in `pom.xml`. Change it (for example to `1.1.0`) when you release a new version, so
you can tell the jars apart on the server.

### How the published releases are built

The jars on the Releases page are built by GitHub Actions, using `.github/workflows/release.yml`, the same way as
this step: Java 21, `mvn clean package`, tests included. To publish a version:

```bash
# 1. set <version>1.1.0</version> in pom.xml, commit and push
git tag v1.1.0
git push origin v1.1.0
```

Pushing the tag starts the workflow (watch it under the repository's **Actions** tab). It refuses to publish if the tag
doesn't match the version in `pom.xml` or a test fails. Otherwise it creates the release with the jar and a
`.sha256` checksum file. To check a download: `sha256sum -c movie-rental-1.1.0.jar.sha256` (on macOS,
`shasum -a 256 -c …`).

---

## Step 6: Run the jar

Stop `mvn spring-boot:run` first, since both use port 8080.

```bash
java -jar target/movie-rental-1.0.0.jar
```

This is exactly what the server will run. Open <http://localhost:8080> again to check it.

---

## Step 7: Try production mode locally

On AWS you'll start the app with the `prod` profile. Try it on your computer first, so you know what it expects.

**macOS / Linux:**

```bash
export SECRET_KEY="$(openssl rand -base64 48)"
export ADMIN_EMAIL=you@example.com
export ADMIN_PASSWORD='choose-a-long-password'
export SESSION_COOKIE_SECURE=false       # only because localhost is plain http
java -jar target/movie-rental-1.0.0.jar --spring.profiles.active=prod
```

**Windows (PowerShell):**

```powershell
$env:SECRET_KEY = -join ((48..122) | Get-Random -Count 48 | ForEach-Object {[char]$_})
$env:ADMIN_EMAIL = "you@example.com"
$env:ADMIN_PASSWORD = "choose-a-long-password"
$env:SESSION_COOKIE_SECURE = "false"
java -jar target/movie-rental-1.0.0.jar --spring.profiles.active=prod
```

What production mode changes:

| | Normal | `prod` |
|---|---|---|
| `SECRET_KEY` | a built-in dev value | **required**, 32+ random characters, or the app refuses to start |
| Demo accounts | created | **not created**; your admin comes from `ADMIN_EMAIL` / `ADMIN_PASSWORD` (12+ characters) |
| Login cookies | sent over http and https | **https only**, unless `SESSION_COOKIE_SECURE=false` |
| Error pages | normal | never show technical details |

Try starting it without `SECRET_KEY`: the app stops and prints what's missing. That check protects real deployments.

> This reuses the H2 database in `./data` from Step 3, so the demo accounts are still in it. Production mode only
> skips *creating* them. For a clean test, stop the app and delete `./data` first.

### Optional: try it with MySQL

On AWS the database is MySQL (Amazon RDS). If you have MySQL 8 on your computer, you can test that combination too:

```bash
export MYSQL_USER=root MYSQL_PASSWORD='your-mysql-password'
java -jar target/movie-rental-1.0.0.jar --spring.profiles.active=prod,mysql
```

The app creates the `reelbox_java` database, and **Flyway** creates the tables from
`src/main/resources/db/migration/`. Look for `Successfully applied 1 migration` in the output.

---

## Settings reference

Everything is configured with environment variables, so the same jar works on your laptop and on AWS.

| Variable | Needed on AWS | Example | What it does |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | yes | `prod,mysql` | Same as `--spring.profiles.active` |
| `SECRET_KEY` | yes | output of `openssl rand -base64 48` | Signs the "remember me" cookie |
| `ADMIN_EMAIL` | first start | `you@example.com` | Creates (or promotes) the admin account |
| `ADMIN_PASSWORD` | first start | 12+ characters | Remove after the admin exists |
| `MYSQL_HOST` | yes | `reelbox-db.xxxx.us-east-1.rds.amazonaws.com` | Database server |
| `MYSQL_PORT` | no | `3306` | Default 3306 |
| `MYSQL_DATABASE` | no | `reelbox_java` | Default `reelbox_java` |
| `MYSQL_USER` / `MYSQL_PASSWORD` | yes | `admin` / … | Database login |
| `PORT` or `SERVER_PORT` | depends | `8080` / `5000` | Port the app listens on (default 8080) |
| `SESSION_COOKIE_SECURE` | if no HTTPS | `false` | Set to `false` only when the site is plain `http://` |

The full list is in the [README](../README.md#configuration).

---

## Troubleshooting

| Message | Cause and fix |
|---|---|
| `release version 21 not supported` | Maven is using an older Java. Check `mvn -version` and set `JAVA_HOME` to JDK 21. |
| `Port 8080 was already in use` | Another copy is running. Stop it, or start this one with `--server.port=8081`. |
| `Database may be already in use` | Two apps are opening the same H2 file in `./data`. Stop the other one. |
| `Refusing to start in production: SECRET_KEY …` | Set `SECRET_KEY` as in Step 7. |
| `ADMIN_PASSWORD must be at least 12 characters` | Use a longer password. |
| You log in and land back on the login page | You're on `http://` in prod mode. Set `SESSION_COOKIE_SECURE=false`. |
| `Tests run: … Failures: 1` | Read the test name and message above the summary; fix the code before deploying. |
| Release workflow: `Tag v… does not match pom.xml version` | Delete the tag (`git push origin :v1.1.0` and `git tag -d v1.1.0`), fix `<version>`, tag again. |

**Next:** [2. Deploying to AWS](02-deploy-aws.md)
