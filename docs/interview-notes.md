# MediConnect: Interview Notes

Questions and answers collected while building MediConnect. Each answer has a **short version** (say this first in an interview) and the **details** (for follow-up questions).

**Topics:** [Docker](#1-docker--docker-compose) · [Spring Data JPA & Hibernate](#2-spring-data-jpa--hibernate) · [Entity design](#3-entity-design) · [Repositories](#4-spring-data-repositories) · [Java](#5-java-fundamentals) · [Project structure](#6-project-structure--practices)

---

## 1. Docker & Docker Compose

### Q: What is the difference between an image and a container?
**Short:** An image is a read-only template. A container is a running instance of that image.

**Details:** The relationship is like a class and an object in Java. `mysql:8` is an image (MySQL 8 already installed), and the part after the colon is the **tag** (the version). You can run many containers from one image, and each container has its own isolated filesystem, network and processes.

### Q: Why use Docker Compose instead of installing MySQL, Redis and Kafka locally?
**Short:** Reproducibility. The whole environment is described in one file and starts with one command.

**Details:**
- Every developer gets the same versions and configuration, so "works on my machine" problems go away.
- `docker compose up -d` starts everything, and `docker compose down` cleans it up.
- Nothing gets installed on your machine itself, so different projects can use different versions side by side.

### Q: What does the port mapping `"3307:3306"` mean?
**Short:** `HOST:CONTAINER`. Port 3307 on my machine forwards to port 3306 inside the container.

**Details:** A container has its own network, so MySQL listens on 3306 *inside* it. To reach it from the host you publish a port. In this project the host's port 3306 was already taken by a local MySQL, so we mapped 3307 to the container's 3306. The app connects to `localhost:3307`.

### Q: Why use a named volume for MySQL?
**Short:** A container's filesystem is temporary. A volume keeps the data when the container is removed or recreated.

**Details:** The volume `mysql_data` is mounted at `/var/lib/mysql`, where MySQL stores its data. `docker compose down` removes containers but keeps volumes. `docker compose down -v` deletes the volumes too, and with them the data.

### Q: You changed `MYSQL_ROOT_PASSWORD` in the compose file but the old password still works. Why?
**Short:** The image reads those environment variables only on first startup, when the data directory is empty.

**Details:** Once the volume has data, MySQL ignores them. To apply new values you must change the password with SQL, or delete the volume with `down -v` (which loses all data).

---

## 2. Spring Data JPA & Hibernate

### Q: What does `spring-boot-starter-data-jpa` give you that the plain MySQL driver doesn't?
**Short:** The driver (JDBC) only lets Java talk to MySQL. The starter adds an ORM, auto-generated repositories, connection pooling and transaction management.

**Details:**
| Layer | Gives you |
|---|---|
| JPA + Hibernate (ORM) | Maps classes to tables with `@Entity`, generates SQL, tracks changes to loaded objects (dirty checking) |
| Spring Data JPA | Repository interfaces such as `JpaRepository`, queries built from method names, pagination and sorting |
| HikariCP | Connection pool: reuses about 10 open connections instead of opening one per request |
| Transaction management | `@Transactional`: everything inside commits together or rolls back together |

With plain JDBC you write the connection handling, SQL, parameter binding and ResultSet-to-object mapping yourself for every query.

### Q: What is the difference between JPA, Hibernate and Spring Data JPA? ⭐ (frequently asked)
**Short:** JPA is the specification, Hibernate is an implementation of it, and Spring Data JPA is a convenience layer on top.

**Details:**
- **JPA** (Jakarta Persistence) is a set of interfaces and annotations (`@Entity`, `EntityManager`) with no working code of its own.
- **Hibernate** is the engine that implements JPA. It generates and runs the SQL.
- **Spring Data JPA** removes boilerplate. You declare an interface and Spring generates the implementation.

### Q: If JPA generates SQL for you, why do you still need to know SQL?
**Short:** Because JPA hides the SQL, not its cost. You need SQL to debug, optimize, and write the queries JPA can't express well.

**Details:**
- **Performance:** you need to read the generated SQL (`show-sql=true`) to spot problems like N+1 queries and missing indexes.
- **Complex queries:** reports, aggregations and window functions are easier to write and faster in native SQL or JPQL.
- **Schema design:** indexes, constraints and data types are database decisions.
- **Debugging:** production problems such as locks, deadlocks and slow queries are diagnosed at the SQL level.

### Q: What is the N+1 query problem? ⭐
**Short:** Loading N parent rows takes 1 query, and then accessing a lazy relationship on each one runs N more queries.

**Details:** If you load 50 appointments and call `appointment.getDoctor()` in a loop, that's 1 + 50 queries.
**Fixes:** `JOIN FETCH` in JPQL, `@EntityGraph`, or batch fetching (`hibernate.default_batch_fetch_size`).
**Detecting it:** enable SQL logging and count the queries per request.

### Q: What does `spring.jpa.hibernate.ddl-auto=update` do? Should you use it in production?
**Short:** Hibernate creates or alters tables to match your entities at startup. It's fine for learning, but **not for production**.

**Details:**
- `update` only *adds* things. It never drops columns, and it doesn't reliably change existing columns. For example, adding a new value to a Java enum does **not** update the MySQL `ENUM` column (we saw this with `role`).
- There's no history, no review step and no rollback.
- **In production:** use `ddl-auto=validate` (or `none`) together with **Flyway** or **Liquibase**. Each schema change is a versioned SQL file that is reviewed, kept in source control and applied in order.

---

## 3. Entity Design

### Q: Why `@Enumerated(EnumType.STRING)` instead of `ORDINAL`? ⭐
**Short:** `ORDINAL` stores the enum's position number. Reordering or inserting enum values then silently corrupts the existing data.

**Details:** With `enum Role { PATIENT, DOCTOR, ADMIN }`, ORDINAL stores `PATIENT = 0`, `DOCTOR = 1`, `ADMIN = 2`. If someone later adds `PHARMACIST` between `DOCTOR` and `ADMIN`, every row that stored `2` now means `PHARMACIST` instead of `ADMIN`. There is no error, just wrong data. `STRING` stores `"ADMIN"`, which survives reordering and is readable in the DB.
**Trade-off:** STRING takes a few more bytes, which is almost always worth it.

### Q: Why `GenerationType.IDENTITY` instead of `AUTO` for MySQL?
**Short:** `IDENTITY` uses MySQL's native `AUTO_INCREMENT`. `AUTO` lets Hibernate choose, and it may use a table-based generator that is slower.

**Details:**
- `AUTO`: on MySQL, Hibernate may create a `hibernate_sequence` table and run extra queries to get IDs. That adds overhead and causes contention under load.
- `IDENTITY`: the database assigns the ID during the INSERT.
- **Trade-off:** with `IDENTITY`, Hibernate must run the INSERT immediately to learn the ID, which disables **JDBC batch inserts**. `SEQUENCE` (in PostgreSQL or Oracle) supports batching, but MySQL has no sequences.

### Q: Why avoid Lombok's `@Data` on JPA entities? ⭐
**Short:** `@Data` generates `equals()`, `hashCode()` and `toString()` from all fields, and that breaks in subtle ways with JPA.

**Details:**
1. **hashCode changes after saving:** before `save()` the `id` is null, and after saving it's set. An entity placed in a `HashSet` before saving can't be found in it afterwards.
2. **Lazy loading:** `toString()` and `equals()` touch every field, including lazy relationships. That can trigger unexpected queries or a `LazyInitializationException`.
3. **Infinite recursion:** in two-way relationships (`Doctor ↔ Appointment`), `toString()` and `hashCode()` call each other forever and cause a `StackOverflowError`.
4. **Hibernate proxies:** Hibernate may hand you a subclass proxy, which breaks the generated `equals()`.

**What to use instead:** `@Getter`, `@Setter` and `@NoArgsConstructor`. If you need equality, write `equals()`/`hashCode()` yourself, based on the ID or a business key.

### Q: Why does a JPA entity need a no-args constructor?
**Short:** Hibernate creates entity objects through reflection when loading rows, and it needs a constructor with no arguments to do that.

### Q: Why is the table named `users` and not `user`?
**Short:** `USER` is a reserved word in several databases (PostgreSQL, H2, SQL Server). `@Table(name = "users")` avoids quoting problems.

### Q: Why store `createdAt` as `Instant` and not `LocalDateTime`? ⭐
**Short:** An `Instant` is an exact point in time (UTC). A `LocalDateTime` has no timezone, so the same value can mean different moments.

**Details:** "2026-12-18 10:00" as a `LocalDateTime` is a different moment in India and in the US. When servers, databases or users are in different timezones, that ambiguity causes bugs. Store `Instant` (UTC) and convert to the user's local time only when you display it.

### Q: What does `@PrePersist` do?
**Short:** It's a JPA lifecycle callback that runs just before an entity is first inserted. We use it to set `createdAt` automatically.

**Related:** `@PreUpdate`, `@PostLoad`, `@PreRemove`. An alternative is Hibernate's `@CreationTimestamp`, or Spring Data's `@CreatedDate` with auditing enabled.

### Q: `unique = true` on `@Column`: is the uniqueness check enough at the application level?
**Short:** No. Check in the app for a friendly error message, but rely on the **DB unique constraint** for correctness.

**Details:** Two registrations with the same email can both pass `existsByEmail()` at the same moment (a race condition). Only the database constraint guarantees uniqueness, so the code must also handle `DataIntegrityViolationException`.

---

## 4. Spring Data Repositories

### Q: You never wrote an implementation of `UserRepository`. Who creates it, and when? ⭐
**Short:** Spring Data creates it at application **startup**. It builds a dynamic **proxy** class that implements the interface and registers it as a Spring bean.

**Details:**
- At startup, Spring scans for interfaces that extend `Repository` and creates a proxy for each one. Methods such as `save()` and `findById()` are handled by `SimpleJpaRepository`.
- Spring **parses the method names**: `findByEmail` becomes `SELECT ... WHERE email = ?`.
- Invalid names, like a field that doesn't exist or `existByEmail` without the "s", make the app **fail at startup**. Mistakes are caught early instead of at runtime.
- The proxy is injected wherever you ask for a `UserRepository` (dependency injection).

### Q: What do you get for free from `JpaRepository`?
`save`, `saveAll`, `findById`, `findAll` (with `Pageable` and `Sort`), `existsById`, `count`, `deleteById`, `flush`, and more.

### Q: Why does `findByEmail` return `Optional<User>`?
**Short:** The user may not exist. `Optional` makes "not found" an explicit case the caller must handle, instead of a null that can cause a `NullPointerException`.

Typical use: `userRepository.findByEmail(email).orElseThrow(() -> new UserNotFoundException(...))`

### Q: Why have `existsByEmail` when `findByEmail(...).isPresent()` gives the same answer?
**Short:** It's more efficient. `existsBy` runs a lightweight `SELECT ... LIMIT 1` without loading and mapping the whole entity.

### Q: How do derived query names work?
**Pattern:** `prefix` + `By` + `FieldName` + optional conditions.
- Prefixes: `findBy`, `existsBy`, `countBy`, `deleteBy`
- Conditions: `And`, `Or`, `Between`, `LessThan`, `Like`, `In`, `OrderBy...`
- Example: `findBySpecialtyAndCityOrderByRatingDesc(String specialty, String city)`

When a name grows too long or complex, use `@Query` with JPQL instead.

---

## 5. Java Fundamentals

### Q: `javax.persistence` vs `jakarta.persistence`?
**Short:** It's the same API under a new name. Java EE moved to the Eclipse Foundation and was renamed **Jakarta EE**, so the package changed from `javax.*` to `jakarta.*`.

Spring Boot 3+ (and 4, which this project uses) requires `jakarta.*`. Older tutorials still use `javax.*`, and that code won't compile here.

### Q: Why use an `enum` for roles instead of a `String`?
**Short:** Type safety. Only valid values can exist, so a typo like `"DOCTER"` is a compile error instead of bad data.

---

## 6. Project Structure & Practices

### Q: Why organize packages by feature (`user/`, `auth/`, `appointment/`) instead of by layer (`controllers/`, `services/`)?
**Short:** Everything for one feature lives together. That makes each module self-contained and easier to split into a microservice later.

**Details:** With packaging by layer, one feature is spread across 4–5 folders, and changing it means touching all of them. Packaging by feature keeps related code together (high cohesion), and package-private visibility can hide each module's internals.
**Talking point:** "I built it as a modular monolith, with module boundaries that line up with future service boundaries."

### Q: What are Conventional Commits?
A commit message format: `type(scope): description`. Types include `feat`, `fix`, `chore`, `docs`, `refactor` and `test`.
Example: `feat(user): add User entity, Role enum and UserRepository`.
**Benefits:** a readable history, generated changelogs, and automatic semantic versioning.
