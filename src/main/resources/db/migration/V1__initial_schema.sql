-- ReelBox initial schema.
--
-- Flyway runs every file in this folder once, in version order, and records it in the
-- flyway_schema_history table. Never edit a migration that has already run somewhere:
-- add a new file instead, for example V2__add_movie_trailer_url.sql.
--
-- The same script runs on H2 (the default database) and on MySQL 8+, so it sticks to
-- syntax both understand. Hibernate checks on startup that the tables match the entities
-- (spring.jpa.hibernate.ddl-auto=validate) and refuses to start if they don't.

create table genres (
    id   bigint      not null auto_increment,
    name varchar(50) not null,
    primary key (id),
    constraint uk_genres_name unique (name)
);

create table directors (
    id          bigint        not null auto_increment,
    name        varchar(120)  not null,
    bio         varchar(2000),
    birth_date  date,
    nationality varchar(60),
    photo_url   varchar(500),
    primary key (id),
    constraint uk_directors_name unique (name)
);

create table actors (
    id          bigint        not null auto_increment,
    name        varchar(120)  not null,
    bio         varchar(2000),
    birth_date  date,
    nationality varchar(60),
    photo_url   varchar(500),
    primary key (id),
    constraint uk_actors_name unique (name)
);

create table users (
    id            bigint       not null auto_increment,
    email         varchar(120) not null,
    password_hash varchar(256) not null,
    first_name    varchar(60)  not null,
    last_name     varchar(60)  not null,
    phone         varchar(30),
    address       varchar(255),
    role          enum ('ADMIN','CUSTOMER','STAFF') not null,
    active        bit          not null,
    created_at    datetime(6)  not null,
    primary key (id),
    constraint uk_users_email unique (email)
);

create table movies (
    id              bigint        not null auto_increment,
    title           varchar(200)  not null,
    tagline         varchar(255),
    description     varchar(2000),
    release_year    integer,
    release_date    date,
    runtime_minutes integer,
    mpaa_rating     varchar(10),
    imdb_rating     decimal(3,1),
    language        varchar(40),
    country         varchar(60),
    poster_url      varchar(500),
    daily_rate      decimal(8,2)  not null,
    total_copies    integer       not null,
    is_active       bit           not null,
    is_featured     bit           not null,
    director_id     bigint,
    created_at      datetime(6)   not null,
    primary key (id),
    constraint fk_movies_director foreign key (director_id) references directors (id)
);

create index idx_movies_title on movies (title);
create index idx_movies_release_year on movies (release_year);

create table movie_genres (
    movie_id bigint not null,
    genre_id bigint not null,
    primary key (genre_id, movie_id),
    constraint fk_movie_genres_movie foreign key (movie_id) references movies (id),
    constraint fk_movie_genres_genre foreign key (genre_id) references genres (id)
);

create table movie_cast (
    id             bigint       not null auto_increment,
    movie_id       bigint       not null,
    actor_id       bigint       not null,
    character_name varchar(120),
    billing_order  integer      not null,
    primary key (id),
    constraint uk_movie_cast_movie_actor unique (movie_id, actor_id),
    constraint fk_movie_cast_movie foreign key (movie_id) references movies (id),
    constraint fk_movie_cast_actor foreign key (actor_id) references actors (id)
);

create table rentals (
    id            bigint        not null auto_increment,
    user_id       bigint        not null,
    movie_id      bigint        not null,
    rented_at     datetime(6)   not null,
    due_at        datetime(6)   not null,
    returned_at   datetime(6),
    rental_days   integer       not null,
    daily_rate    decimal(8,2)  not null,
    rental_fee    decimal(10,2) not null,
    late_fee      decimal(10,2) not null,
    late_fee_paid bit           not null,
    primary key (id),
    constraint fk_rentals_user foreign key (user_id) references users (id),
    constraint fk_rentals_movie foreign key (movie_id) references movies (id)
);

create index idx_rentals_due_at on rentals (due_at);
create index idx_rentals_returned_at on rentals (returned_at);

create table payments (
    id         bigint        not null auto_increment,
    user_id    bigint        not null,
    rental_id  bigint        not null,
    amount     decimal(10,2) not null,
    kind       enum ('LATE_FEE','RENTAL') not null,
    method     enum ('CARD','CASH','PAYPAL') not null,
    reference  varchar(40)   not null,
    created_at datetime(6)   not null,
    primary key (id),
    constraint uk_payments_reference unique (reference),
    constraint fk_payments_user foreign key (user_id) references users (id),
    constraint fk_payments_rental foreign key (rental_id) references rentals (id)
);

create index idx_payments_created_at on payments (created_at);

create table reviews (
    id         bigint        not null auto_increment,
    user_id    bigint        not null,
    movie_id   bigint        not null,
    rating     integer       not null,
    comment    varchar(2000),
    created_at datetime(6)   not null,
    primary key (id),
    constraint uk_reviews_user_movie unique (user_id, movie_id),
    constraint fk_reviews_user foreign key (user_id) references users (id),
    constraint fk_reviews_movie foreign key (movie_id) references movies (id)
);

create table wishlist_items (
    id         bigint      not null auto_increment,
    user_id    bigint      not null,
    movie_id   bigint      not null,
    created_at datetime(6) not null,
    primary key (id),
    constraint uk_wishlist_items_user_movie unique (user_id, movie_id),
    constraint fk_wishlist_items_user foreign key (user_id) references users (id),
    constraint fk_wishlist_items_movie foreign key (movie_id) references movies (id)
);
