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

### MySQL

```bash
MYSQL_USER=root MYSQL_PASSWORD=secret java -jar target/movie-rental-1.0.0.jar --spring.profiles.active=mysql
```

This uses the database `reelbox_java` and creates it if the user is allowed to. Use a different database from the
Python app's `movie_rental`: the table layouts differ slightly. For example, roles are stored in upper case and
`movie_cast` has its own id column.

## Configuration

Set these as environment variables, or the matching `reelbox.*` keys in `application.properties`.

| Variable | Default | Meaning |
|---|---|---|
| `SECRET_KEY` | dev value | Signs the remember-me cookie. **Set a long random value in production.** |
| `PORT` | 8080 | HTTP port |
| `DATABASE_URL` / `DATABASE_USER` / `DATABASE_PASSWORD` | H2 file in `./data` | JDBC connection |
| `MYSQL_HOST` / `MYSQL_PORT` / `MYSQL_USER` / `MYSQL_PASSWORD` / `MYSQL_DATABASE` | localhost / 3306 / root / empty / reelbox_java | Used with the `mysql` profile |
| `RENTAL_DEFAULT_DAYS` | 3 | Rental period selected by default |
| `RENTAL_MAX_DAYS` | 14 | Longest rental period |
| `LATE_FEE_PER_DAY` | 1.50 | Fee per late day; any part of a day counts as a full day |
| `LATE_GRACE_HOURS` | 1 | A return within this window after the due time isn't late |
| `MAX_ACTIVE_RENTALS` | 5 | Most movies one customer can rent at once |
| `SEED` / `SEED_DEMO_DATA` | true / true | Load the sample catalog / demo accounts into an empty database |
| `SESSION_COOKIE_SECURE` | false | Set to `true` when served over HTTPS |

`GET /healthz` returns 200 when the database answers, for load-balancer health checks.

## Tests

```bash
mvn test
```

24 end-to-end tests run on an in-memory H2 database. They cover the catalog search and filters, authentication and
access control, CSRF, renting (stock, limits, blockers), late fees and the grace period, returns and fee payment,
reviews, wishlist, account pages, and the admin screens.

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
src/test/java/com/reelbox/ReelBoxApplicationTests.java
```

## Notes
- **Payments are simulated.** No card data is collected. To take real payments, replace `rent()` and `payLateFee()` in
  `RentalService` with a payment provider such as Stripe Checkout.
- Posters for the sample movies are in `static/posters/`. They are small images from each film's Wikipedia article,
  for demo use only. For other movies, enter an `https://` URL or a `/posters/...` path. A movie with no poster gets a
  coloured placeholder.
- Tables are created and updated by Hibernate (`ddl-auto=update`). Before you change the schema of a live database,
  add Flyway or Liquibase.

## Credits

ReelBox was created by **[netdevspaces](https://netdevspaces.com)** as a teaching project. Every page footer has a
"Built by netdevspaces.com" credit; please keep it when you deploy or adapt the app.
