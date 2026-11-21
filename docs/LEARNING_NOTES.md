# LedgerPay: Learning Notes

> Short revision notes. One block per concept: meaning, key code, mistakes, interview Qs.

---

# Phase 0: Setup

## 1. JVM, JRE, JDK
- **JVM** runs bytecode (`.class` files) on any OS.
- **JRE** = JVM + standard libraries, enough to **run** Java.
- **JDK** = JRE + tools like `javac`, needed to **build** Java.
```bash
javac Hello.java   # compile → Hello.class (bytecode)
java Hello         # JVM runs it
java Hello.java    # Java 11+: run one file directly (small files only)
```
- **Mistakes:** the file name doesn't match the class name; only a JRE installed (so no `javac`).
- **Q:** JDK vs JRE? → The JDK has the compiler (to build); the JRE only runs programs.
- **Q:** Why does Java run everywhere? → Code compiles to bytecode, and every OS has its own JVM.

## 2. LTS versions
- **LTS** = Long-Term Support (years of updates): **17, 21, 25**. Other versions get only 6 months.
- We use **Java 17 (Temurin)**. Java 23 is short-term and out of support.
- **Q:** Why pick an LTS version? → Companies need long security support and stability.

## 3. PATH and JAVA_HOME
- **PATH** = the folders Windows searches for commands. **The first match wins** (top to bottom).
- **JAVA_HOME** = where the JDK lives. Maven and IntelliJ read it.
- **User** variables override **System** variables with the same name.
- An open terminal keeps the **old** values, so open a new one after changes.
```bash
where.exe java          # list every java found, in order
echo $env:JAVA_HOME
```
- **Mistake:** `java -version` shows 17 but JAVA_HOME still points to 23, so Maven uses the wrong Java.

## 4. Maven
- A **build tool**: downloads libraries + compiles, tests and packages.
- `pom.xml` = the shopping list. **Maven Central** = the store. `~/.m2/repository` = the local cache (fridge).
- Fixed folders: code in `src/main/java`, tests in `src/test/java`.
- A dependency = `groupId` + `artifactId` + `version`.
```bash
mvn compile        # compile
mvn test           # run tests
mvn package        # build the .jar
mvn dependency:tree "-Dincludes=io.jsonwebtoken"   # see where a library comes from
```
- In PowerShell, put quotes around `-D...` options.
- **Mistake:** the `package` line doesn't match the folders; a typo in groupId/artifactId → `Could not find artifact`.
- **Q:** What is `pom.xml`? → The project's config: its libraries, Java version and build settings.

## 5. Maven: parent, properties, scopes, transitive, CVE
- **`spring-boot-starter-parent`** fixes tested versions of hundreds of libraries, so Spring deps need no `<version>`.
- **Properties** keep versions in one place:
```xml
<jjwt.version>0.13.0</jjwt.version>
<version>${jjwt.version}</version>
```
- **Scopes:** `compile` (default), `runtime` (only when running, e.g. `jjwt-impl`), `test` (only for tests, never in the final jar).
- **Transitive dependency** = a dependency of a dependency (the charger that comes with the phone).
- **CVE** = a public ID for a known security bug. Score 0–10.
- Always check **compatibility** (springdoc **3.2.1** ↔ Spring Boot **4.2**).
- **Q:** Why is `jjwt-impl` runtime scope? → Our code uses only the API; the implementation is needed only when the app runs.
- **Q:** A CVE in a test-scope library: is production affected? → No, test libraries aren't in the jar.

## 6. Maven Wrapper (`mvnw`)
- A script in the project that downloads the **exact Maven version** the project wants, so everyone builds the same way.
- **IntelliJ tip:** "Unable to create injector" error → Settings → Build Tools → Maven → **Bundled (Maven 3)** → Reload.

## 7. HTTP basics (Postman)
- **Methods:** GET = read, POST = create, PUT/PATCH = update, DELETE = remove.
- **Status codes:** 200 OK, 201 Created, 400 Bad input, 401 Not logged in, 403 Not allowed, 404 Not found, 409 Conflict, 500 Server error.
- **Headers** = extra info (`Authorization`, `Idempotency-Key`, `X-Correlation-Id`). **Body** = the data (JSON).
- **Q:** 401 vs 403? → 401 = we don't know who you are. 403 = we know you, but you're not allowed.

## 8. Docker (intro, full topic in Phase 14)
- **Image** = the recipe (read-only). **Container** = a running copy of an image.
- **Docker Hub** = the store for images. Docker on Windows uses **WSL 2**.
```bash
docker run hello-world
```
- **Q:** Image vs container? → An image is a template; a container is a running instance of it.

## 9. k6 (intro, used in Phase 17)
- A load-testing tool: fakes many users and measures speed.
- **p95 latency** = 95% of requests were faster than this time.

## 10. MySQL: server, database, user, privileges
- **Server** = the building, **database** = a room, **user + privileges** = who can enter which room.
- **Least privilege:** the app uses `ledgerpay_app`, not `root`.
```sql
CREATE DATABASE ledgerpay CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'ledgerpay_app'@'localhost' IDENTIFIED BY '...';
GRANT ALL PRIVILEGES ON ledgerpay.* TO 'ledgerpay_app'@'localhost';
```
- `utf8mb4` stores every character (₹, Hindi, emoji). `@'localhost'` = login only from this PC.
- **Mistakes:** the app uses root; `utf8` instead of `utf8mb4`.
- **Q:** Why not use root in the app? → If the app is hacked, the attacker gets the whole DB server.

## 11. Spring and Spring Boot
- **Framework** = ready-made code for the common work; you write the business logic.
- **Spring Boot** = auto-configuration + starters + built-in Tomcat server.
```java
@SpringBootApplication           // Boot app + scan this package and its sub-packages
public class BackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);   // start Spring + Tomcat (8080)
    }
}
```
- Classes **outside** `com.ledgerpay` are **not scanned**, so Spring ignores them.
- Package names are always **lowercase** (`com.ledgerpay`).
- **IntelliJ tip:** "Project JDK is not defined" → Setup SDK → 17.
- **Q:** Spring vs Spring Boot? → Boot adds auto-config, starters and an embedded server, so there's much less setup.

## 12. Environment variables and `.env`
- Settings that live **outside** the code. Secrets (passwords) must **never** be in code or Git.
```java
String secret = System.getenv("MY_SECRET");   // null if not set
```
```bash
$env:MY_SECRET = "hello123"    # only for this terminal window
```
- `.env` (real secrets) is in `.gitignore`. `.env.example` (fake values) **is** committed.
- Spring reads `.env` with:
```properties
spring.config.import=optional:file:.env[.properties]
spring.datasource.password=${DB_PASSWORD}
```
- Real environment variables (Docker/AWS) **override** file values.
- **Mistake:** logging or printing secrets. Print the length at most, never the value.
- **Q:** How do you keep DB passwords out of GitHub? → Env variables + `.env` in `.gitignore` + `.env.example` for others.

## 13. `spring.jpa.hibernate.ddl-auto`
| Value | Effect |
|---|---|
| `none` | nothing |
| `validate` | only checks tables (production) |
| `update` | adds missing tables/columns (dev, **we use this**) |
| `create` | **drops everything**, recreates |
| `create-drop` | create + drop on shutdown (tests) |
- **Mistake:** `create` on a real DB = all data lost on restart.
- **Q:** Which value in production? → `validate` (or `none`) + migrations like Flyway.

## 14. HikariCP (connection pool)
- Keeps DB connections open and ready (taxis at a stand). Requests borrow one and give it back.
- The log line `HikariPool-1 - Start completed` means connected to the DB.

## 15. Actuator and default Spring Security
- `/actuator/health` shows the app's health (`db`, `diskSpace`, `ping`...). We expose only `health,info`.
- Adding Spring Security locks **everything** by default, **except `/actuator/health`** (it stays public for health checks).
- Dev login: user `user` + the generated password from the log (it changes on every restart).
- **Basic Auth** header = `Basic base64(user:password)`. **Base64 is encoding, not encryption.**
- **Q:** Is Basic Auth secure? → Only over HTTPS. Credentials go with every request, so APIs prefer JWT.

## 16. Git: monorepo and `.gitignore`
- **Monorepo** = one repo for backend + frontend + docs (`ledgerpay/`).
- `.gitignore` patterns: `.env` (any folder), `.env.*`, `!.env.example` (`!` = except), `target/`, `node_modules/`.
- **Always check** that `.env` isn't tracked before the first commit.
