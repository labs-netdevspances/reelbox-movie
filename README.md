# ReelBox — Movie Rental (Java)

A movie-rental web app built with **Java 21, Spring Boot 3.5, Thymeleaf, Spring Security and Spring Data JPA**.
Created by [netdevspaces](https://netdevspaces.com). It is a port of the Python/Flask app in
`../../python/movie-rental-app`. It has the same rental rules and sample catalog, with its own visual design.

## Features

**Customers**
- Sign up (logged in straight away), log in with "remember me", log out, edit your profile, change your password
- Catalog: search by title, actor, director or description. Filter by genre, year, MPAA rating, IMDb score or
  "available now". Sort by title, newest, most rented, customer rating, IMDb rating or price. Results are paginated.
- Movie pages: poster, tagline, director, cast with character names, genres, runtime, IMDb score, star rating,
  copies in stock and related movies
- Actor and director pages with filmography
- Rent for 1–14 days. The checkout shows the price; payment by card, PayPal or cash is simulated.
- My rentals: due dates with a progress bar and the late fee so far; return a movie; rental history
- Late fees are charged per started day after a grace period and paid online. You can't rent while you have an
  overdue rental, unpaid fees or the maximum number of active rentals.
- Reviews (only for movies you've rented), wishlist, payment history

**Staff and admins** (`/admin`)
- Dashboard: KPIs, revenue chart for the last 6 months, most-rented movies, overdue list, recent rentals
- Movies: create, edit, archive or restore, feature on the home page. Admins can delete movies that were never
  rented. Pick a director or type a new one. Enter the cast as `Actor | Character` lines; new actors are created
  automatically.
- Rentals: filter by active, overdue, unpaid fees, returned or all. Check movies in at the counter. Admins can waive
  late fees.
- Users: search and view each user's rentals and payments. Admins can edit details, change roles and disable accounts.

**Security**: BCrypt password hashing, CSRF protection on every form, role-based access, login redirects limited to
this site, and a row lock (`SELECT … FOR UPDATE`) so two customers can't rent the last copy at the same moment.

### Not ported (yet)
These parts of the Python app are not in this version: admin pages for genres, actors and directors (they are still
created through the movie form), the payments ledger, review moderation, CSV exports, and the AWS deployment guides.

## Design

The Java edition has its own look, different from the Python app's dark, glassy theme. It is styled like a retro
video store and a cinema ticket:
- cream "paper" and ink colors, with cinema red and marquee gold as accents
- bold outlines and solid offset shadows instead of blur and glow
- Fraunces for headings, DM Sans for text, and JetBrains Mono for prices, labels and tags
- movie cards drawn as ticket stubs, with a perforated tear line, a gold IMDb stamp and a "Rented out" stamp
- the featured movie in a marquee frame with chasing lights, and a scrolling genre ticker

The light theme is the default. The toggle in the navbar switches to a dark "projection booth" theme. Animations are
turned off when the visitor's system asks for reduced motion. All styles are in `static/css/style.css`.

## Run it

Requirements: JDK 21 or newer and Maven 3.9+.

```bash
mvn spring-boot:run          # http://localhost:8080
```

On first start the app creates its tables and loads 22 sample movies with posters, cast and directors. It also adds
demo users, rentals, reviews and payments. Data is kept in an H2 file under `./data/`; delete that folder to start over.
See [Database](#database) for MySQL and for changing the tables.

| Role | Email | Password |
|---|---|---|
| Admin | admin@example.com | Admin123! |
| Staff | staff@example.com | Staff123! |
| Customer | jane@example.com | Customer123! |
| Customer (has an overdue rental and an unpaid fee) | john@example.com | Customer123! |

To build a jar and run it:

```bash
mvn package
java -jar target/movie-rental-1.0.0.jar
```

### Deploying it

A ready-to-run jar for each version is on the [Releases page](https://github.com/labs-netdevspances/reelbox-movie/releases),
built and tested by GitHub Actions when a `v*` tag is pushed.

Step-by-step guides for students:
1. [Building ReelBox](docs/01-build.md): tools, tests, the executable jar, trying production mode locally
2. [Deploying to AWS](docs/02-deploy-aws.md): EC2 + RDS, or Elastic Beanstalk + RDS

For maintainers: [3. Releasing a new version](docs/03-releasing.md), tagging `main` to publish a release.

### Production mode

Use the `prod` profile for any copy that is reachable from the internet:

```bash
export SECRET_KEY="$(openssl rand -base64 48)"
export ADMIN_EMAIL=you@example.com
export ADMIN_PASSWORD='a-long-unique-password'        # 12+ characters
java -jar target/movie-rental-1.0.0.jar --spring.profiles.active=prod          # or prod,mysql
```

In production mode the app:
- **refuses to start** unless `SECRET_KEY` is set to a random value of at least 32 characters
- loads the sample movie catalog but **no demo accounts**. Instead it creates your admin from `ADMIN_EMAIL` and
  `ADMIN_PASSWORD`, or promotes an existing user with that email. Once the account exists, remove `ADMIN_PASSWORD`
  from the environment; an existing user's password is never changed.
- sends login cookies **only over HTTPS**. For a lab served over plain HTTP, set `SESSION_COOKIE_SECURE=false`, or
  logging in will silently fail.
- trusts `X-Forwarded-*` headers from a reverse proxy or load balancer (nginx, AWS ALB, Elastic Beanstalk)
- never shows stack traces or error details to visitors

## Database

ReelBox needs no database setup. By default it uses **H2**, a database that runs inside the app and keeps its data in
`./data/reelbox.mv.db`. Only one running app can open that file, so use MySQL for anything you deploy.

### MySQL

```bash
MYSQL_USER=root MYSQL_PASSWORD=secret java -jar target/movie-rental-1.0.0.jar --spring.profiles.active=mysql
```

This uses the database `reelbox_java` and creates it if the user is allowed to. Use a different database from the
Python app's `movie_rental`: the table layouts differ slightly. For example, roles are stored in upper case and
`movie_cast` has its own id column.

### Changing the tables (Flyway)

The tables are created by [Flyway](https://documentation.red-gate.com/flyway) from the SQL files in
`src/main/resources/db/migration/`. On startup Flyway runs each file it hasn't run yet, in version order, and records
it in the `flyway_schema_history` table. Hibernate then checks that the tables match the Java entities and **refuses to
start if they don't**, naming the missing table or column.

To change the schema, for example to add a trailer link to movies:

1. Add the field to the entity (`domain/Movie.java`).
2. Add a new file with the next version number, such as `V2__add_movie_trailer_url.sql`:
   ```sql
   alter table movies add column trailer_url varchar(500);
   ```
3. Restart the app. Flyway applies V2 once, on every database where the app runs.

Rules to follow:
- **Never edit a migration that has already run** on any database. Flyway stores a checksum of each file and refuses
  to start when one changes. Fix a mistake with another migration.
- Write SQL that both H2 and MySQL accept (`V1__initial_schema.sql` shows the types to use), since the same files run
  on both. Check with `mvn test`, which runs every migration on H2.

Databases created by ReelBox before Flyway was added are recognised as being at version 1 and keep their data.

## Configuration

Set these as environment variables, or the matching `reelbox.*` keys in `application.properties`.

| Variable | Default | Meaning |
|---|---|---|
| `SECRET_KEY` | dev value | Signs the remember-me cookie. **Required in production: 32+ random characters.** |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | — | Create or promote this admin account on startup (password 12+ characters) |
| `PORT` | 8080 | HTTP port |
| `DATABASE_URL` / `DATABASE_USER` / `DATABASE_PASSWORD` | H2 file in `./data` | JDBC connection |
| `MYSQL_HOST` / `MYSQL_PORT` / `MYSQL_USER` / `MYSQL_PASSWORD` / `MYSQL_DATABASE` | localhost / 3306 / root / empty / reelbox_java | Used with the `mysql` profile |
| `RENTAL_DEFAULT_DAYS` | 3 | Rental period selected by default |
| `RENTAL_MAX_DAYS` | 14 | Longest rental period |
| `LATE_FEE_PER_DAY` | 1.50 | Fee per late day; any part of a day counts as a full day |
| `LATE_GRACE_HOURS` | 1 | A return within this window after the due time isn't late |
| `MAX_ACTIVE_RENTALS` | 5 | Most movies one customer can rent at once |
| `SEED` / `SEED_DEMO_DATA` | true / true | Load the sample catalog / demo accounts into an empty database (demo accounts are always off in `prod`) |
| `SESSION_COOKIE_SECURE` | false (true in `prod`) | Send login cookies only over HTTPS |

`GET /healthz` returns 200 when the database answers, for load-balancer health checks.

## Tests

```bash
mvn test
```

31 tests run on in-memory H2 databases. They cover the catalog search and filters, authentication and access
control, CSRF, renting (stock, limits, blockers), late fees and the grace period, returns and fee payment, reviews,
wishlist, account pages, the admin screens, production mode (startup checks and the first admin account), and the database
migrations (a new database, one created before Flyway, and a schema that no longer matches the entities).

## Project layout

```
src/main/java/com/reelbox/
  ReelBoxApplication.java
  config/     SecurityConfig, RentalProperties (business rules), DataSeeder (sample data), AppUserDetails
  domain/     JPA entities: Movie, Director, Actor, MovieCast, Genre, User, Rental, Payment, Review, WishlistItem
  repo/       Spring Data repositories
  service/    RentalService (rent / return / pay / waive), LateFees, CatalogService (search), CurrentUser
  web/        controllers (Main, Auth, Rental, Account, Admin), form objects, view helpers
src/main/resources/
  templates/  Thymeleaf pages; layout.html + fragments.html hold the shared layout and components
  static/     css/style.css (the ReelBox design system) and posters/
  db/migration/  Flyway migrations: V1__initial_schema.sql, then V2__..., V3__...
src/test/java/com/reelbox/  ReelBoxApplicationTests, config/ProductionModeTests, config/DatabaseMigrationTests
```

## Notes
- **Payments are simulated.** No card data is collected. To take real payments, replace `rent()` and `payLateFee()` in
  `RentalService` with a payment provider such as Stripe Checkout.
- Posters for the sample movies are in `static/posters/`. They are small images from each film's Wikipedia article,
  for demo use only. For other movies, enter an `https://` URL or a `/posters/...` path. A movie with no poster gets a
  coloured placeholder.

## Credits and license

ReelBox was created by **[netdevspaces](https://netdevspaces.com)** as a teaching project. Every page footer has a
"Built by netdevspaces.com" credit; please keep it when you deploy or adapt the app.

Copyright 2026 netdevspaces. Licensed under the [Apache License, Version 2.0](LICENSE). If you redistribute this
code or a modified version, you must keep the [NOTICE](NOTICE) file and the copyright notices.

The movie posters in `static/posters/` belong to their studios and distributors. They are included only to
illustrate the sample catalog and are not covered by the Apache License.
