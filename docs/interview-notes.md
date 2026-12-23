# MediConnect: Interview Notes

Questions and answers collected while building MediConnect. Each answer has a **short version** (say this first in an interview) and the **details** (for follow-up questions).

**Topics:** [Docker](#1-docker--docker-compose) · [Spring Data JPA & Hibernate](#2-spring-data-jpa--hibernate) · [Entity design](#3-entity-design) · [Repositories](#4-spring-data-repositories) · [Java](#5-java-fundamentals) · [Project structure](#6-project-structure--practices) · [REST API design](#7-rest-api-design--dtos) · [Spring core](#8-spring-core--layering) · [Spring Security](#9-spring-security) · [Error handling](#10-error-handling) · [JWT](#11-jwt-authentication) · [Overriding & debugging](#12-java-overriding--debugging) · [Relationships, search & performance](#13-relationships-search--performance-doctor-module) · [Booking & concurrency](#14-booking--concurrency-appointment-module)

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

---

## 7. REST API Design & DTOs

### Q: Walk me through what happens when a request hits your Spring Boot API. ⭐
**Short:** Security filters, then DispatcherServlet, then JSON is converted to a DTO, then validation, then controller, service, repository, DB, and back through a response DTO that is converted to JSON.

**Details (MediConnect register flow):**
1. **Spring Security filter chain** checks whether the URL is allowed (`/api/auth/**` is public).
2. **DispatcherServlet** (Spring's front controller) finds the handler method from `@RequestMapping` and `@PostMapping`.
3. **Jackson** turns the JSON body into a `RegisterRequest` record (`@RequestBody`).
4. **Bean Validation** runs because of `@Valid`. If it fails, the controller is never called and `MethodArgumentNotValidException` is thrown.
5. The **controller** delegates to the **service**, which applies the business rules (no ADMIN self-registration, no duplicate email, hash the password).
6. The **repository's `save()`** makes Hibernate run `@PrePersist` and then the `INSERT`. MySQL assigns the id.
7. The entity is converted to a **response DTO** (`UserResponse.from(user)`), then Jackson turns it into JSON and the status is set (201).

### Q: Why use DTOs instead of returning or accepting entities directly? ⭐
**Short:** DTOs decouple the API contract from the database model and control exactly what goes in and out.

**Details:**
1. **No data leaks:** the password hash and internal fields never reach the client, and fields added to the entity later aren't exposed automatically.
2. **No mass assignment:** a client can't set `id`, `role` or `createdAt` by sending extra JSON fields.
3. **Decoupling:** renaming a DB column doesn't break API clients.
4. **No lazy-loading or recursion problems** during JSON serialization.
5. **One DTO per use case:** e.g. `UserResponse` (public, minimal) vs `UserProfileResponse` (the owner's own view, including phone).

**Principle: data minimization.** Return only what the screen needs, especially personal data (phone, medical info) in a healthcare app.

### Q: What is a Java record, and why use it for DTOs?
**Short:** An immutable data carrier. The constructor, accessors, `equals`, `hashCode` and `toString` are generated.

**Details:** `record UserResponse(Long id, String email) {}`. The accessors are `id()` and `email()`, with no `get` prefix. Records are immutable, which suits DTOs (data in transit shouldn't change). **They are not suitable for JPA entities**, because entities need a no-args constructor and mutable fields.

### Q: What is a static factory method like `UserResponse.from(user)`?
**Short:** A static method that creates an instance. Here it holds the entity-to-DTO mapping in one place.

**Benefits:** it has a descriptive name, the mapping logic is reused by every endpoint, and a new field means one change instead of many. At larger scale, teams use **MapStruct** to generate these mappers.

### Q: Which HTTP status codes do you use, and when? ⭐
| Situation | Status |
|---|---|
| Resource created (register, booking) | **201 Created** |
| Successful read | **200 OK** |
| Successful delete or cancel with no body | **204 No Content** |
| Invalid input or validation failed | **400 Bad Request** |
| Not authenticated (no or invalid token) | **401 Unauthorized** |
| Authenticated but not allowed (patient calling an admin API) | **403 Forbidden** |
| Resource doesn't exist | **404 Not Found** |
| Conflicts with existing state (duplicate email, slot taken) | **409 Conflict** |
| Unexpected server bug | **500 Internal Server Error** |

**Common trap:** 401 means "who are you?", and 403 means "I know who you are, but you can't do this".

---

## 8. Spring Core & Layering

### Q: Why split the code into controller, service and repository? ⭐
**Short:** Separation of concerns. The controller handles HTTP, the service holds business logic, and the repository handles data access.

**Details:** Thin controller, fat service. The service can be reused (by an admin endpoint, a Kafka consumer or a scheduled job) and unit-tested without HTTP. The repository can be mocked in service tests.

### Q: Constructor injection vs field injection (`@Autowired` on fields)? ⭐
**Short:** Prefer constructor injection: dependencies can be `final`, it's testable without Spring, and failures happen at startup.

**Details:**
1. `final` fields make dependencies immutable.
2. Tests can do `new AuthService(mockRepo, mockEncoder)` without a Spring context.
3. A missing bean fails at startup instead of causing a `NullPointerException` at runtime.
4. A constructor with many parameters makes a class that does too much easy to spot.

In this project, Lombok's `@RequiredArgsConstructor` generates the constructor for every `final` field.

### Q: What do `@Configuration` and `@Bean` do?
**Short:** `@Configuration` marks a class that defines beans. Each `@Bean` method's return value is created once by Spring and injected wherever it's needed.

**Real bug from this project:** `filterChain()` was missing `@Bean`, so Spring never called it and silently used its **default** security, which blocked everything with 401 Basic auth. The clue was a `JSESSIONID` cookie appearing even though the config said `STATELESS`. **Lesson:** a method without `@Bean` in a `@Configuration` class is just an ordinary method that nothing calls.

### Q: `org.springframework.transaction.annotation.Transactional` vs `jakarta.transaction.Transactional`?
**Short:** Use Spring's in Spring apps. Both work for basic cases, but only Spring's supports `readOnly`, `isolation`, `propagation`, `rollbackFor` and `timeout`.

**Related gotcha:** by default, `@Transactional` rolls back only on **unchecked** exceptions (`RuntimeException`) and errors, not checked exceptions, unless you set `rollbackFor`.

### Q: Why normalize input like email (`toLowerCase().trim()`), and where?
**Short:** So `Test@Mail.com` and `test@mail.com` are the same user. Normalize **once** at the entry point, then use that single value everywhere.

**Real bug from this project:** the duplicate check used the raw email while the save used the normalized one, so a differently-cased duplicate got past the check and hit the DB constraint (an ugly 500).

---

## 9. Spring Security

### Q: What is the SecurityFilterChain?
**Short:** An ordered chain of servlet filters that every request passes through before reaching the DispatcherServlet. It handles authentication, authorization, CSRF, sessions and so on.

`authorizeHttpRequests` rules are evaluated **in order, first match wins**, so put specific rules (`/api/auth/**` permitAll) before general ones (`anyRequest().authenticated()`).

### Q: Why disable CSRF in a JWT API? ⭐
**Short:** CSRF exploits the browser sending **cookies** automatically. A JWT sent in the `Authorization` header is never attached automatically, so a CSRF attack has nothing to use.

**Caveat:** if the JWT is stored in a cookie, CSRF protection must be turned back on, for example with SameSite cookies plus CSRF tokens.

### Q: What does `SessionCreationPolicy.STATELESS` mean?
**Short:** The server creates no HTTP session (no `JSESSIONID`). Every request must authenticate itself, e.g. with a JWT.

**Why it matters:** any server instance can handle any request without sticky sessions or shared session storage, so it **scales horizontally**.

### Q: Why BCrypt for passwords instead of SHA-256 or MD5? ⭐
**Short:** BCrypt is deliberately **slow**, with an adjustable cost, and **salted**. Fast hashes let attackers test billions of guesses per second.

**Details:**
- **Salt:** a random value per password, so identical passwords produce different hashes and precomputed rainbow tables are useless.
- **Cost factor:** `$2a$10$...` means 2¹⁰ rounds. Raise it as hardware gets faster.
- Hash format: `$2a$` (algorithm), `10$` (cost), then 22 characters of salt, then the hash.
- **Alternatives:** Argon2 (memory-hard, the modern recommendation) and PBKDF2. Never use MD5 or SHA-1/256 alone for passwords.
- Use `passwordEncoder.matches(raw, hash)` to check a password. You never "decrypt" a hash.

### Q: How do you stop users registering themselves as ADMIN?
**Short:** Validate on the server in the service layer. Reject privileged roles in self-registration, and create admins only through a protected admin flow or a seed script.

Trusting a role sent by the client is a **privilege escalation** bug (related to mass assignment).

---

## 10. Error Handling

### Q: How do you handle exceptions globally in Spring Boot? ⭐
**Short:** With a `@RestControllerAdvice` class containing `@ExceptionHandler` methods, one per exception type, each returning a consistent error body.

**Details (MediConnect):**
| Exception | Status |
|---|---|
| `EmailAlreadyExistsException` (custom) | 409 |
| `MethodArgumentNotValidException` (failed `@Valid`) | 400, with a per-field `errors` map |
| `IllegalArgumentException` (business rule) | 400 |
| `HttpMessageNotReadableException` (bad JSON, invalid enum) | 400 |
| `Exception` (catch-all) | 500, generic message, full details logged on the server |

Spring picks the **most specific** matching handler, so the catch-all `Exception` handler only runs when nothing else matches.

### Q: What is `ProblemDetail`?
**Short:** Spring's built-in implementation of **RFC 9457** (formerly 7807), the standard JSON error format: `type`, `title`, `status`, `detail`, `instance`, plus custom properties via `setProperty`.

**Why it's useful:** every error has the same shape, so the frontend can handle all errors with one piece of code.

### Q: Why return a generic message for 500 errors?
**Short:** Exception messages and stack traces can leak internals (SQL, table names, file paths, library versions) that help attackers. Log the details on the server and show the client a generic message.

### Q: Your API returned 403 with an empty body for a validation error. Why? ⭐ (real bug from this project)
**Short:** The exception wasn't handled, so Spring Boot forwarded the request to `/error`. `/error` wasn't in `permitAll()`, so Spring Security blocked the error page itself, and the real 400 or 409 was hidden behind a 403.

**Fix:** handle exceptions in `@RestControllerAdvice`, **and** add `/error` to `permitAll()` as a safety net.

### Q: Checked vs unchecked exceptions: why does `EmailAlreadyExistsException` extend `RuntimeException`?
**Short:** Unchecked exceptions don't need `throws` declarations everywhere, they trigger `@Transactional` rollback by default, and they're caught centrally by the global handler. Business errors in Spring apps are typically unchecked.

---

## 11. JWT Authentication

### Q: What is a JWT, and what is inside it? ⭐
**Short:** A signed token with three parts, `header.payload.signature`. The payload carries claims such as user id, role and expiry.

**Details:** The payload is only Base64-encoded, so anyone can read it. Never put secrets in it. The signature proves that nobody changed it: editing `PATIENT` to `ADMIN` makes the signature check fail.

### Q: Walk me through JWT authentication in your project. ⭐
1. The user logs in, and the server checks the password with `passwordEncoder.matches()`.
2. The server returns a signed JWT that expires after 1 hour.
3. The client sends `Authorization: Bearer <token>` with each request.
4. `JwtAuthenticationFilter` verifies the signature and expiry, then stores an `AuthUser` in the `SecurityContextHolder`.
5. Spring Security applies the access rules, and the controller reads the caller with `@AuthenticationPrincipal`.

### Q: Why extend `OncePerRequestFilter`?
**Short:** It makes sure the filter logic runs only once per request, even if the request is forwarded internally. We override `doFilterInternal`.

### Q: Why does the filter continue the chain when the token is bad?
**Short:** The filter only identifies the caller. The authorization rules decide who gets in. Public URLs still work, and protected ones return 401.

### Q: Why use `addFilterBefore`?
**Short:** The caller must be known before Spring Security checks the authorization rules, so the JWT filter has to run earlier in the chain.

### Q: Why is there no `@Component` on the filter?
**Short:** Spring Boot also registers every `Filter` bean with the servlet container, outside the security chain. Creating it inside `SecurityConfig` keeps it only where we want it.

### Q: An admin changes a user's role while their token is still valid. What happens? ⭐
**Short:** The old role keeps working until the token expires, because the server trusts the token and doesn't check the database.

**Ways to handle it:** short-lived access tokens with refresh tokens, a token blacklist in Redis, or a token version stored on the user. Each check adds a lookup, so it trades some statelessness for control.

### Q: Why does login give the same error for an unknown email and a wrong password?
**Short:** Different messages would let an attacker find out which emails are registered (**user enumeration**).

### Q: Why `GET /users/me` instead of `GET /users/{id}`?
**Short:** The id comes from the verified token, so a user can't change the URL to read someone else's data. That bug is called **IDOR** (insecure direct object reference).

### Q: How do you manage secrets? (real mistake from this project)
**Short:** Keep them out of Git and pass them in as environment variables (`jwt.secret=${JWT_SECRET}`) or through a secrets manager.

**What happened:** the first JWT secret was committed. Deleting it from the file isn't enough, because it stays in Git history. The fix was to **replace the key**, which makes the leaked one useless.

---

## 12. Java: Overriding & Debugging

### Q: Overriding vs overloading? ⭐
| | Overriding | Overloading |
|---|---|---|
| Parameters | Same | Different |
| Where | Child class replaces a parent method | Usually the same class |
| Chosen at | Runtime | Compile time |

`@Override` makes the compiler check that the parent method really exists, so typos are caught.

### Q: How do you read a long stack trace?
**Short:** Start from the last `Caused by:`, which is usually the root cause. For example, "Unable to determine Dialect" was really "Connection refused", because the MySQL container was stopped.

---

## 13. Relationships, Search & Performance (Doctor module)

### Q: Why a separate `doctors` table instead of more columns in `users`?
**Short:** Specialty, city and fee apply only to doctors, so in `users` they would be empty for every patient. A separate table linked by `user_id` keeps both tables clean.

### Q: What does `@JoinColumn(name = "user_id", unique = true)` do?
**Short:** It adds a foreign key column pointing to `users.id`. `unique = true` makes the database allow only one doctor profile per user.

### Q: LAZY vs EAGER loading? ⭐
**Short:** LAZY loads related data when it is first used. EAGER loads it every time. Prefer LAZY, and fetch extra data only in the queries that need it.

**Trap:** `@OneToOne` and `@ManyToOne` are EAGER by default, so set `fetch = FetchType.LAZY` yourself.

### Q: Tell me about a performance problem you fixed. ⭐ (real example from this project)
**Short:** Doctor search had an N+1 problem. Three doctors took 4 queries: 1 for the list and 1 per doctor to get the name from `users`. Adding `@EntityGraph(attributePaths = "user")` made Hibernate use a JOIN, which brought it down to 1.

**Follow-up, "Why not use EAGER?"** It loads the user even when it isn't needed, and queries built from method names can still run one extra query per row.

### Q: How does pagination work in Spring Data? ⭐
**Short:** The client sends `page`, `size` and `sort`. Spring puts them in a `Pageable`, and the repository returns a `Page` with the rows and the totals.

**Details:** The SQL uses `LIMIT` and `OFFSET`, plus a `COUNT` query when the total isn't already known.
**Follow-up:** a large `OFFSET` is slow, because MySQL reads and throws away all the skipped rows. For very deep pages, use keyset (cursor) pagination: `WHERE id > last_seen_id LIMIT 10`.

### Q: How does the index on `(specialty, city)` help? ⭐
**Short:** MySQL goes straight to the matching rows instead of reading the whole table.

**Leftmost prefix rule:** this index helps searches on `specialty`, or on `specialty` and `city` together, but not on `city` alone.
**Cost:** every index makes inserts and updates a little slower and takes up space.

### Q: Why `BigDecimal` for money?
**Short:** `double` can't store many decimal values exactly (`0.1 + 0.2` gives `0.30000000000000004`). `BigDecimal` is exact.

### Q: How do you restrict an API to one role? ⭐
**Short:** With `@PreAuthorize("hasRole('DOCTOR')")` on the method and `@EnableMethodSecurity` on the configuration class.

**Trap:** without `@EnableMethodSecurity`, `@PreAuthorize` is silently ignored, so always test with a user who should be refused.

### Q: `findById` vs `getReferenceById`?
**Short:** `findById` runs a query and returns an `Optional`. `getReferenceById` returns a stand-in holding only the id, and loads the row when another field is used. It's handy for setting a foreign key.

### Q: `@RequestParam` vs `@RequestBody` vs `@PathVariable`?
| Annotation | Reads from | Used for |
|---|---|---|
| `@RequestParam` | `?city=Pune` | Searching, filtering, paging |
| `@RequestBody` | JSON body | Creating or updating |
| `@PathVariable` | `/doctors/5` | Choosing one item |

---

## 14. Booking & Concurrency (Appointment module)

### Q: How do you stop two patients from booking the same slot? ⭐⭐
**Short:** With optimistic locking: a `@Version` column on the slot. The UPDATE includes `WHERE version = ?`. If someone else changed the row first, 0 rows match, Hibernate throws an exception, and we return 409.

**Details:**
- SQL: `UPDATE time_slots SET status='BOOKED', version=1 WHERE id=5 AND version=0`
- Spring wraps the failure as `OptimisticLockingFailureException`, which `GlobalExceptionHandler` maps to **409 Conflict**.
- Tested: 10 races of two simultaneous bookings gave exactly one 201 and one 409 each time, and the database never had a slot with two bookings.

### Q: Optimistic vs pessimistic locking? ⭐
| | Optimistic (`@Version`) | Pessimistic (`SELECT ... FOR UPDATE`) |
|---|---|---|
| How | Check at save time that nobody changed the row | Lock the row while reading it |
| Best when | Conflicts are rare (booking a slot) | Conflicts are frequent (one hot counter) |
| Cost | Loser must retry or show an error | Others wait, so throughput is lower and deadlocks are possible |

### Q: If you already check `status == AVAILABLE`, why do you need `@Version`? ⭐
**Short:** Two requests can pass the `if` at the same moment, because both read AVAILABLE before either writes. The `if` handles the normal case; `@Version` handles the race. This is the **check-then-act** problem.

### Q: Tell me about a concurrency bug you found. ⭐⭐ (real story from this project)
**Short:** My race test returned a **deadlock (500)** instead of 409. Inserting the appointment ran first and put a shared lock on the slot row (through the foreign key), so both transactions held that lock and then waited on each other to UPDATE the slot. I fixed it with `saveAndFlush(slot)` before the insert, so the versioned UPDATE runs first and the loser gets a clean 409.

**Why the order was wrong:** `IDENTITY` ids make `save()` INSERT straight away, while dirty-checked updates run only at commit.
**Lesson:** the order of SQL statements matters for locking; test concurrency for real, not just in theory.

### Q: What is dirty checking?
**Short:** Inside a `@Transactional` method, Hibernate remembers every entity it loaded. At commit it compares them and runs UPDATEs for the changed ones automatically, so no `save()` call is needed.
**Use `saveAndFlush`** when you need the SQL to run *now* (for example, to control order or to catch an error at that point).

### Q: Why return 404 (not 403) when a user touches someone else's appointment? ⭐
**Short:** A 403 confirms the resource exists. A 404 reveals nothing. This prevents **IDOR** (Insecure Direct Object Reference) and id-guessing.
**In code:** `findById(id).filter(a -> a.getPatient().getId().equals(userId)).orElseThrow(NotFound)`.

### Q: Why `/doctors/me/slots` instead of `/doctors/{id}/slots` for creating slots?
**Short:** The doctor comes from the JWT, not the URL, so a doctor can't create slots in another doctor's calendar by changing an id.

### Q: Why does `ddl-auto=update` cause problems?
**Short:** It only **adds** tables and columns; it never changes or removes existing ones. Our `appointments.id` was created without `AUTO_INCREMENT` and stayed that way after the Java code was fixed.
**In production:** use migration tools (**Flyway** or **Liquibase**) with versioned SQL scripts, and `ddl-auto=validate`.

### Q: Why is cancel a `PATCH` and not a `DELETE`?
**Short:** We change the appointment's status and keep the record for history and audit. `DELETE` would remove it.

### Q: Why does Spring wrap database exceptions (`DataAccessException`)?
**Short:** So your code depends on Spring's generic exceptions (`OptimisticLockingFailureException`, `CannotAcquireLockException`), not on MySQL or Hibernate classes. If you switch database or ORM, your handlers still work.
