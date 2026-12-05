## Java Record
- Similar to a Kotlin data class with `val` properties.
- Generates constructor, accessors, equals(), hashCode(), and toString().
- Record fields are final; no generated copy() method.
- Example: `record CreateOrderRequest(String customerId) {}`

## @RequestBody
- Reads the HTTP request body and converts JSON into a Java object using an HTTP message converter.
- Example: `createOrder(@RequestBody CreateOrderRequest request)`
- Different from @RequestParam, which reads request parameters.


## @RestController and @PostMapping
- @RestController handles HTTP requests and returns response data.
- @PostMapping maps an HTTP POST request to a method.
- @RequestMapping('/api/orders') defines the base URL.


## Sprint 1 — Validation, Exception Handling & HTTP Responses

### Custom Validation Messages
- `@NotBlank` rejects null, empty, and whitespace-only strings.
- `@NotBlank(message = "Customer ID is required")` overrides the default message.
- `@Valid` triggers validation on the incoming `@RequestBody` DTO.

### Global Exception Handling
- `@RestControllerAdvice` centralizes exception handling across REST controllers.
- `@ExceptionHandler(MethodArgumentNotValidException.class)` handles request DTO validation failures.
- `MethodArgumentNotValidException` provides field errors through `getBindingResult().getFieldErrors()`.
- `error.getField()` returns the field name; `error.getDefaultMessage()` returns the validation message.
- A centralized handler avoids duplicating error handling in controllers.

### ResponseEntity<T>
- `ResponseEntity<T>` represents an HTTP response, including status, headers, and body.
- `ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errors)` returns HTTP 400 with validation errors.
- `ResponseEntity.status(HttpStatus.CREATED).body(message)` returns HTTP 201.
- HTTP 201 means a resource was created; our current endpoint only simulates creation, without persistence.

### Interview Takeaways
- Difference between `@Valid` and `@NotBlank`: one triggers object validation, the other defines a constraint.
- Difference between `@RestControllerAdvice` and `@ExceptionHandler`: one defines centralized advice, the other maps an exception type to a handler method.
- Difference between 200, 201, 404 and 400: successful request, resource creation, endpoint not available and invalid request respectively.

## Sprint 1 — Enums, Domain Models & DTO Mapping

### 1. Java Enums

An `enum` represents a fixed set of named constants.

We created `OrderStatus`:

```java
public enum OrderStatus {
    CREATED,
    INVENTORY_RESERVED,
    CONFIRMED,
    REJECTED,
    DISPATCHED,
    ACTIVATED
}
```

**Why use an enum instead of a String?**

- Provides compile-time type safety.
- Prevents arbitrary or misspelled status values in Java code.
- Makes business states explicit.
- Helps when implementing order lifecycle transitions.

**Kotlin comparison:** `enum class OrderStatus { CREATED, ... }`

### 2. Enums and JSON Serialization

Our response DTO now uses:

```java
public record CreateOrderResponse(
    String orderId,
    String customerId,
    OrderStatus status
) {}
```

Inside Java, the status is `OrderStatus.CREATED`.

Spring's JSON converter normally serializes it as:

```json
"status": "CREATED"
```

**Key learning:** We improved Java type safety without changing the JSON response contract.

### 3. Domain Model vs DTO

We created `SimOrder` to represent an order within our application.

| Model | Responsibility |
|---|---|
| `CreateOrderRequest` | Incoming API data |
| `SimOrder` | Internal business data |
| `CreateOrderResponse` | Outgoing API data |

`SimOrder` includes `simType` and `planCode`, which are needed internally but aren't currently included in the response.

**Why separate them?** Internal business models can evolve independently of the public API contract.


### Interview Takeaways

- **Enum vs String:** Enums provide compile-time type safety for a finite set of values.
- **Domain model vs DTO:** Domain models represent business concepts; DTOs define data exchanged across boundaries.
- **Why map DTOs?** To avoid tightly coupling API contracts to internal models.
- **Refactoring:** We changed the internal implementation without changing the API's observable behavior.

## Sprint 1 — In-Memory Repository, Optional & GET APIs

### 1. Repository Layer

We introduced `InMemoryOrderRepository` with `@Repository`.

Responsibilities:
- `OrderController`: Handles HTTP requests and responses.
- `OrderService`: Handles business logic.
- `InMemoryOrderRepository`: Handles order storage and retrieval.

The service receives the repository through constructor injection.

**Interview takeaway:** Separating data access from business logic improves maintainability, testability, and makes it easier to replace storage implementations.

### 2. ConcurrentHashMap

We used:

```java
private final Map<String, SimOrder> orders =
        new ConcurrentHashMap<>();
```

Why?
- Spring Boot can process multiple HTTP requests concurrently.
- The repository is a shared singleton bean.
- `HashMap` is not safe for unsynchronized concurrent modifications.
- `ConcurrentHashMap` supports thread-safe individual operations such as `put()` and `get()`.

Important: Thread-safe individual operations do not automatically make multi-step business operations atomic.

**Kotlin comparison:** Kotlin/JVM can use the same `ConcurrentHashMap` class.

### 3. Java Optional

Our repository returns:

```java
public Optional<SimOrder> findById(String orderId) {
    return Optional.ofNullable(orders.get(orderId));
}
```

`Optional` explicitly represents a value that might be absent.

- Existing order: `Optional` containing a `SimOrder`.
- Missing order: `Optional.empty()`.
- `isPresent()` returns `false` when empty.

**Kotlin comparison:** `Optional<SimOrder>` is conceptually similar to returning `SimOrder?`.

### 4. GET Endpoint and @PathVariable

We added:

```java
@GetMapping("/{orderId}")
public ResponseEntity<SimOrder> getOrderById(
        @PathVariable String orderId) {

    return orderService.getOrderById(orderId)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
}
```

`@GetMapping` maps an HTTP GET request to a controller method.

`@PathVariable` extracts a value from the URL.

Example: `/api/orders/abc-123` supplies `abc-123` as the `orderId`.

### 5. Optional.map() and Method References

`map(ResponseEntity::ok)` transforms an existing `SimOrder` into a `ResponseEntity<SimOrder>` with HTTP 200.

`ResponseEntity::ok` is a Java method reference, equivalent here to:

```java
order -> ResponseEntity.ok(order)
```

`orElseGet()` provides an alternative response if the Optional is empty.

### 6. HTTP Response Semantics

| Operation | HTTP status |
|---|---|
| Create an order | 201 Created |
| Retrieve an existing order | 200 OK |
| Retrieve a missing order | 404 Not Found |
| Submit an invalid order request | 400 Bad Request |

### 7. Current Limitations

- Orders are stored only in application memory.
- Restarting the application deletes all stored orders.
- Different application instances would have separate maps.
- The GET endpoint currently exposes `SimOrder` directly instead of a dedicated response DTO.

Later, we'll replace in-memory storage with PostgreSQL and Spring Data JPA.

### Interview Takeaways

- Why use a repository layer?
- `HashMap` vs `ConcurrentHashMap`.
- `Optional` vs returning `null`.
- `@PathVariable` vs `@RequestBody`.
- Method references and `Optional.map()`.
- HTTP 200 vs 201 vs 400 vs 404.
- Why in-memory storage is unsuitable for durable production data.
## Sprint 1 — Unit Testing with JUnit and Mockito

### Key concepts learned

**JUnit:** Provides `@Test` and assertions such as `assertEquals()` and `assertTrue()`.

**Mockito:** Creates mock dependencies, configures their behavior, and verifies interactions.

- `@ExtendWith(MockitoExtension.class)` integrates Mockito with JUnit.
- `@Mock` creates a mock repository.
- `@InjectMocks` constructs the service and injects its mocked dependencies.

**Arrange–Act–Assert:** Organizes tests into setup, execution, and verification.


### Troubleshooting lessons

- Maven initially ran with Java 8 instead of Java 21, preventing Java records from compiling.
- Switching `JAVA_HOME` and `PATH` to Java 21 resolved the compilation issue.
- IntelliJ IDEA 2023.3.4's method-level JUnit runner encountered a compatibility error with JUnit 6.
- Running tests through Maven Surefire worked successfully.

### Interview takeaways

- Unit tests should isolate business logic from infrastructure.
- Assertions verify returned results; Mockito verification checks interactions with dependencies.
- Stubbing allows deterministic testing of success and failure scenarios.


## Mock vs Real Repository — Testing Insights

### 1. Comparing test approaches

| | Mockito unit test | Service + repository test |
|---|---|---|
| `OrderService` | Real | Real |
| `InMemoryOrderRepository` | Mock | Real |
| `save()` | Records the call | Executes `Map.put()` |
| `findById()` | Returns stubbed/default value | Executes `Map.get()` |
| Data actually stored? | ❌ No | ✅ Yes |
| Spring Boot context? | ❌ No | ❌ No |

### 2. How the two approaches work

**With Mockito**

```text
OrderService.createOrder()
         |
         v
MockRepository.save(order)
         |
         v
Records interaction only
(No ConcurrentHashMap update)
```

**With a real repository**

```text
OrderService.createOrder()
         |
         v
RealRepository.save(order)
         |
         v
ConcurrentHashMap.put(id, order)
         |
         v
RealRepository.findById(id)
         |
         v
Order successfully retrieved
```

### 3. Key annotations and methods

| Feature | Purpose |
|---|---|
| `@Mock` | Creates a fake dependency |
| `@InjectMocks` | Injects mocks into a real object |
| `when().thenReturn()` | Defines mock behavior |
| `verify().save(expectedOrder)` | Checks the argument passed to `save()` |
| `ArgumentCaptor` | Captures arguments for inspection |
| `assertEquals()` | Checks actual vs expected values |

### 4. Why no stubbing for `createOrder()`?

`OrderService` is real, so its method executes normally:

`Request → SimOrder → save() → CreateOrderResponse`

The response is **constructed by the service**, not returned by the repository.

### 5. Test organization

```text
src/test/java/.../
  service/
    OrderServiceTest.java
       → Mockito unit tests

    OrderServiceRepositoryTest.java
       → Real service + real repository

  SimOrderPlatformApplicationTests.java
       → Spring context startup test
```

**Interview takeaway:** Mock tests verify isolated behavior and interactions. Tests using real collaborators verify that components work together. A verified mock `save()` call does not prove data was stored.


## Sprint 1 — Immutability and Domain State Transitions

### 1. State Transitions in Domain Models

A **state transition** represents a valid change from one business state to another.

Instead of allowing unrestricted status updates, domain methods enforce permitted transitions.

```java
public SimOrder markInventoryReserved() {
    if (status != OrderStatus.CREATED) {
        throw new InvalidOrderStateTransitionException(
            "Invalid order state: " + status
        );
    }

    return new SimOrder(
        orderId, customerId, simType, planCode,
        OrderStatus.INVENTORY_RESERVED
    );
}
```

- Business rules remain inside the domain model.
- Invalid transitions are rejected explicitly.
- Immutable records return a new instance rather than modifying existing state.
- A Java record has no automatically generated `copy()` method, unlike a Kotlin data class.

**Interview takeaway:** Encapsulating state transitions prevents invalid business states and avoids scattering validation logic across services and controllers.

### 2. Immutability vs Persistence

Creating an updated immutable object does not automatically update stored data.

```java
SimOrder updated = order.markInventoryReserved();
repository.save(updated);
```

- `updated` is a new object.
- The original record remains unchanged.
- The repository must store the new version.

**Key learning:** Object immutability and persistence are separate concerns.

---

## Sprint 1 — Custom Exceptions and HTTP Error Handling

### 1. Custom Runtime Exceptions

Custom exceptions represent specific application or business failures.

```java
public class InvalidOrderStateTransitionException
        extends RuntimeException {

    public InvalidOrderStateTransitionException(String message) {
        super(message);
    }
}
```

- `RuntimeException` is unchecked.
- Java does not require unchecked exceptions to be declared with `throws`.
- Custom exception types allow precise error handling.
- Avoid using generic exceptions when callers need to distinguish business failures.

**Kotlin comparison:** Kotlin exceptions are also unchecked.

### 2. HTTP 409 Conflict

HTTP 409 indicates that a request conflicts with the current state of a resource.

Example: attempting a state transition that is not permitted from the current status.

| Status | Meaning |
|---|---|
| 400 | Invalid request |
| 404 | Resource not found |
| 409 | Conflict with current resource state |
| 500 | Unexpected server failure |

**Interview takeaway:** A business-state conflict should not normally be reported as an unexpected server error.

### 3. Handling Multiple Exceptions

`@ExceptionHandler` can handle more than one exception type.

```java
@ExceptionHandler({
    InvalidOrderStateTransitionException.class,
    InsufficientInventoryException.class
})
public ResponseEntity<?> handleConflict(RuntimeException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(Map.of("message", ex.getMessage()));
}
```

- One handler can support multiple exception classes.
- Group exceptions when they share HTTP response semantics.
- Avoid mapping every `RuntimeException` to a business error, as this can hide programming defects.

**Interview takeaway:** Exception handlers should be organized around meaningful error semantics, not necessarily one method per exception class.

---

## Sprint 1 — Mockito and Spring Test Annotations

### @Mock vs @InjectMocks vs @MockitoBean

| Annotation | Purpose | Spring context? |
|---|---|---|
| `@Mock` | Creates a Mockito mock | No |
| `@InjectMocks` | Injects available mocks into the object under test | No |
| `@MockitoBean` | Overrides a bean with a Mockito mock in the Spring test context | Yes |

**Plain Mockito unit test:**

```text
@InjectMocks OrderService
          |
          v
    @Mock Repository
```

**Spring MVC test:**

```text
@WebMvcTest
     |
     v
Real Controller
     |
     v
@MockitoBean Service
```

- `@InjectMocks` does not create a Spring bean.
- `@MockitoBean` is useful when testing Spring-managed components.
- Mocking a dependency verifies isolated behaviour, not the real dependency's implementation.

**Interview takeaway:** Choose mocking annotations based on whether the test uses Mockito alone or a Spring application context.

---

## Sprint 1 — JUnit Exception Assertions

### assertThrows()

`assertThrows()` verifies that executing a block produces an expected exception type.

```java
assertThrows(
    InvalidOrderStateTransitionException.class,
    () -> service.reserveInventory(orderId)
);
```

- The second argument is a lambda executed by JUnit.
- The test fails if no exception is thrown.
- It also fails if an incompatible exception type is thrown.
- `assertThrows()` accepts the specified exception type or a subclass.

**Interview takeaway:** Test failure scenarios explicitly, not just successful results.

---

## Sprint 1 — Concurrency and Atomicity

### Thread Safety vs Atomic Business Operations

`ConcurrentHashMap` makes individual operations such as `get()` and `put()` thread-safe.

However:

```text
Read → Validate → Update → Save
```

is not automatically atomic.

Two threads can read the same initial state and independently attempt updates.

**Key distinction:**

- **Thread-safe operation:** An individual operation can be performed safely across threads.
- **Atomic operation:** The operation completes as one indivisible unit from the perspective of other threads.

Database transactions alone do not automatically prevent every race condition; appropriate locking, constraints, or concurrency-control strategies may also be required.

**Interview takeaway:** Thread-safe collections do not automatically guarantee business-level consistency.


## Java & Spring — Learning Checkpoint: State Transitions and Testing

### 1. Java `Function<T, R>`
- Represents a function that takes `T` and returns `R`.
- Useful when the workflow stays the same but one operation changes.

```java
Function<SimOrder, SimOrder> transition;
transition.apply(order);
```

Kotlin equivalent: `(SimOrder) -> SimOrder`

### 2. Method References (`::`)
- Pass an existing method as a function without executing it immediately.

```java
SimOrder::markConfirmed
// Equivalent to:
order -> order.markConfirmed()
```

- The method runs when `transition.apply(order)` is called.

### 3. DRY vs YAGNI
- **DRY:** Avoid duplicating logic that must stay consistent.
- **YAGNI:** Don't build abstractions before they're needed.
- Extract repeated workflows into private helpers first.
- Create shared components only when multiple consumers genuinely need them.

### 4. Variable Scope
- Prefer local variables unless multiple methods need access.
- Smaller scope means less unnecessary shared state.

```java
private OrderService service;

@BeforeEach
void setUp() {
    var repository = new InMemoryOrderRepository();
    service = new OrderService(repository);
}
```

### 5. JUnit `@BeforeEach`
- Runs before every test method.
- Creates fresh test state and avoids test-order dependencies.
- Use helper methods for repeated actions; `@BeforeEach` for common setup.

**Rule:** Reuse setup logic, not mutable test state.

### 6. Testing Persisted State
- A correct return value doesn't guarantee the update was saved.
- Verify the operation's result **and** retrieve the value again.

```java
assertEquals(CONFIRMED, service.confirmOrder(id).orElseThrow().status());
assertEquals(CONFIRMED, service.getOrderById(id).orElseThrow().status());
```

### 7. State Machine & Business Invariants
- A state machine defines valid changes between states.
- Enforce rules inside domain methods, not controllers.
- Immutable objects return a new instance instead of changing themselves.

Example: `CREATED → CONFIRMED` is forbidden if inventory must be reserved first.

### 8. State Validation vs Idempotency
- **State validation:** Is this operation allowed right now?
- **Idempotency:** Can it be retried without additional unintended effects?

Example:
- Second confirmation returning `409` = invalid transition.
- Repeated confirmation returning the same result without extra effects = idempotent behavior.

### 9. Thread Safety vs Atomicity
- `ConcurrentHashMap` protects individual map operations.
- It does **not** make `read → validate → save` one atomic operation.
- Concurrent requests may both pass the same validation.

**Solution:** Use appropriate database transactions and concurrency control.

---

# Java & Spring — Learning Checkpoint: Database Fundamentals and Schema Management

## 1. In-Memory Collections vs In-Memory Databases

An in-memory Java collection and an in-memory database are fundamentally different.

H2 is a relational database engine that can operate in memory or use persistent file-based storage.

| Feature | ConcurrentHashMap | H2 (In-memory) | PostgreSQL |
|---|---|---|---|
| Relational database | No | Yes | Yes |
| SQL support | No | Yes | Yes |
| JDBC support | No | Yes | Yes |
| Database schema | No | Yes | Yes |
| Database transactions | No | Yes | Yes |
| Durable storage | No | No | Yes |
| Flyway/Liquibase support | No | Yes | Yes |

PostgreSQL provides durable storage, database transactions, data integrity constraints and shared access across application instances.

**Interview takeaway:** H2 is a real relational database engine, whereas ConcurrentHashMap is a Java data structure. In-memory describes where data is stored, not whether something is a database.

---

## 2. JDBC (Java Database Connectivity)

JDBC is a standard Java API for communicating with relational databases.

It allows applications to:

- Obtain database connections.
- Execute SQL statements.
- Process query results.
- Manage database transactions.

Example:

```java
try (Connection connection = dataSource.getConnection();
     PreparedStatement statement = connection.prepareStatement(
         "SELECT * FROM orders WHERE order_id = ?")) {

    statement.setString(1, orderId);

    try (ResultSet result = statement.executeQuery()) {
        while (result.next()) {
            System.out.println(result.getString("order_id"));
        }
    }
}
```

PreparedStatement supports parameter binding, which helps prevent SQL injection when used correctly.

Try-with-resources automatically closes resources implementing AutoCloseable.

### JDBC API vs JDBC Driver

| Component | Responsibility |
|---|---|
| JDBC API | Defines standard Java database interfaces |
| JDBC driver | Implements database-specific communication |
| Database server | Executes SQL and manages data |

**Interview takeaway:** JDBC provides a standard database connectivity API. Database-specific JDBC drivers implement the communication required by individual database engines.

---

## 3. ORM (Object-Relational Mapping)

ORM maps object-oriented application models to relational database structures.

```text
Java Object                    Database Row

orderId = "123"      <----->   order_id = "123"
customerId = "C001"  <----->   customer_id = "C001"
status = CREATED     <----->   status = "CREATED"
```

ORM reduces repetitive code required for:

- Mapping database rows to Java objects.
- Mapping Java objects to database rows.
- Generating SQL statements.
- Managing entity persistence.

ORM does not eliminate the need to understand SQL, indexes, transactions or query performance.

**Interview takeaway:** ORM is an abstraction over relational persistence, not a replacement for database knowledge.

---

## 4. JPA vs Hibernate vs Spring Data JPA

| Technology | Responsibility |
|---|---|
| JPA (Jakarta Persistence) | Persistence specification and standard API |
| Hibernate | ORM framework implementing JPA |
| Spring Data JPA | Repository abstraction built on JPA |
| JDBC | Standard database connectivity API |
| PostgreSQL | Relational database engine |

### JPA

JPA defines standard persistence contracts, annotations and APIs.

Examples:

```java
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
```

JPA is a specification, not an ORM engine.

### Hibernate

Hibernate implements JPA and provides functionality such as:

- Entity mapping.
- SQL generation.
- Persistence context management.
- Dirty checking.
- Entity lifecycle management.

Hibernate uses JDBC internally to communicate with relational databases.

### Spring Data JPA

Spring Data JPA reduces repository boilerplate by providing repository implementations at runtime.

```java
public interface OrderJpaRepository
        extends JpaRepository<OrderEntity, String> {
}
```

Methods such as save(), findById() and deleteById() are provided without requiring manual implementation.

### Persistence Architecture

```text
Application Service
        |
        v
Spring Data JPA
        |
        v
JPA EntityManager / Hibernate
        |
        v
DataSource / HikariCP
        |
        v
JDBC Driver
        |
        v
PostgreSQL
```

### save() Does Not Necessarily Execute SQL Immediately

Spring Data JPA generally uses EntityManager.persist() for new entities and EntityManager.merge() for existing entities, based on its entity-newness detection.

Hibernate may defer SQL execution until the persistence context is flushed.

Flushing synchronises pending persistence-context changes with the database.

Flushing and committing a transaction are different operations.

**Interview takeaway:** JPA defines the contract, Hibernate implements it, and Spring Data JPA simplifies its usage.

---

## 5. DataSource and HikariCP

### DataSource

DataSource is a standard Java interface used to obtain database connections.

```java
import javax.sql.DataSource;
```

A DataSource may provide pooled or non-pooled connections, depending on its implementation.

It abstracts connection acquisition from application code.

### HikariCP

HikariCP is a JDBC connection-pooling library commonly auto-configured by Spring Boot.

Creating a physical database connection involves network communication, authentication and resource allocation.

Repeatedly creating and destroying physical connections is expensive.

Connection pooling allows existing connections to be reused.

```text
Application Requests
        |
        v
+-----------------------------+
|       Connection Pool       |
|                             |
| Connection 1 - In use       |
| Connection 2 - In use       |
| Connection 3 - Available    |
| Connection 4 - Available    |
+-----------------------------+
        |
        v
     Database
```

### Connection Lifecycle

1. Application requests a connection.
2. Connection pool provides an available connection.
3. Application performs database operations.
4. Application closes the logical connection.
5. Connection is returned to the pool for reuse.

Calling close() on a pooled connection normally returns it to the pool rather than closing the underlying physical connection.

When all connections are occupied, additional callers may wait until a connection becomes available or a configured timeout is reached.

### Benefits

- Reduced connection creation overhead.
- Improved resource utilisation.
- Controlled database connection count.
- Better performance under concurrent requests.

Increasing the connection pool size does not necessarily improve performance. Excessive connections can overload the database.

**Interview takeaway:** Hibernate manages object-relational persistence, whereas HikariCP manages reusable database connections.

---

## 6. Spring Boot DataSource Auto-Configuration

Spring Boot can automatically configure database infrastructure based on available dependencies and configuration properties.

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/example_db
spring.datasource.username=example_user
spring.datasource.password=example_password
```

### JDBC URL Structure

| Component | Meaning |
|---|---|
| jdbc | JDBC URL prefix |
| postgresql | Database subprotocol |
| localhost | Database server host |
| 5432 | Database server port |
| example_db | Database name |

Spring Boot can automatically configure a DataSource and connection pool without requiring explicit bean definitions.

Production credentials should be supplied through external configuration or secrets-management services rather than hardcoded into source control.

**Interview takeaway:** Spring Boot auto-configuration uses available dependencies, configuration properties and conditional configuration to initialise infrastructure.

---

## 7. Docker Infrastructure Fundamentals

| Component | Responsibility |
|---|---|
| Docker image | Packaged software and runtime environment |
| Docker container | An instance of an image |
| Docker Engine | Creates and manages containers |
| Docker CLI | Sends commands to Docker Engine |
| Dockerfile | Instructions for building an image |
| Docker volume | Storage independent of the container's writable layer |

### Docker CLI vs Docker Engine

Installing the Docker CLI does not mean that Docker Engine is running.

```text
Docker CLI
    |
    v
Docker Engine
    |
    v
Docker Containers
```

On macOS, Docker Desktop provides the environment required to run Docker Engine.

```bash
open -a Docker
docker info
```

### Common Docker Commands

| Command | Purpose |
|---|---|
| docker info | Check Docker Engine availability |
| docker ps | List running containers |
| docker ps -a | List all containers |
| docker run | Create and start a new container |
| docker start | Start an existing container |
| docker stop | Stop a running container |
| docker restart | Restart a container |
| docker logs | Inspect container logs |
| docker exec | Execute a command inside a running container |

### docker run vs docker start

docker run creates and starts a new container.

docker start starts an existing stopped container while preserving its configuration.

A stopped container does not need to be recreated every time it is required.

**Interview takeaway:** Docker CLI is the client, Docker Engine manages containers, and an image is the template from which containers are created.

---

## 8. Docker Volumes and Persistent Storage

A container has a writable filesystem layer, but data stored only in that layer may be lost when the container is removed.

Docker volumes allow data to be stored independently of the container.

```text
PostgreSQL Container
        |
        v
Named Docker Volume
        |
        v
Persistent Database Files
```

Example volume configuration for PostgreSQL 17:

```bash
-v postgres-data:/var/lib/postgresql/data
```

If the container is removed and recreated using the same compatible volume, the database files remain available.

Stopping a container does not itself delete its writable layer or attached volumes.

A persistent volume is not a substitute for a database backup.

**Interview takeaway:** Containers should be replaceable, while persistent application data should have an independent storage lifecycle.

---

## 9. Docker Port Mapping and Networking

Example:

```bash
-p 5432:5432
```

The first port is the host port.

The second port is the container port.

```text
Application on Host
        |
        v
localhost:5432
        |
        v
Docker Port Mapping
        |
        v
PostgreSQL Container:5432
```

The host port and container port do not have to be identical.

```bash
-p 5433:5432
```

The application connects to host port 5433, while PostgreSQL continues listening on container port 5432.

For local-only access, a published port can be bound to the loopback interface:

```bash
-p 127.0.0.1:5432:5432
```

### Container-to-Container Communication

Containers connected to the same user-defined Docker network can communicate using container or service names.

```text
Application Container
        |
        v
postgres:5432
        |
        v
PostgreSQL Container
```

Inside a container, localhost refers to that container's own network environment, not another container.

Containers on the same network do not generally need published host ports to communicate with each other.

**Interview takeaway:** Host-to-container and container-to-container communication use different networking arrangements.

---

## 10. Hibernate Schema Management

DDL stands for Data Definition Language.

Examples include CREATE TABLE, ALTER TABLE and DROP TABLE.

Hibernate supports automatic schema management through:

```properties
spring.jpa.hibernate.ddl-auto=validate
```

| Option | Behaviour |
|---|---|
| none | No automatic schema management |
| validate | Validates existing schema against entity mappings |
| update | Attempts automatic schema changes |
| create | Recreates the schema at startup |
| create-drop | Creates the schema and drops it on normal shutdown |

Automatic schema generation can be useful in disposable development environments.

However, production schema changes should generally be controlled through versioned database migrations.

A production-oriented approach is:

```text
Flyway / Liquibase -> Manage database schema
Hibernate          -> Validate entity mappings
```

Hibernate validation does not verify every possible database constraint or index.

**Interview takeaway:** Schema evolution and ORM entity mapping are separate responsibilities.

---

## 11. Database Migrations

A database migration is a controlled change to an existing database schema or its data.

Examples:

- Creating tables.
- Adding columns.
- Creating indexes.
- Adding constraints.
- Transforming existing data.

Application code can be replaced during deployment, but existing production data must normally be preserved.

Version-controlled migrations allow database structures to evolve alongside application code.

```text
V1 -> Create table
V2 -> Add column
V3 -> Create index
V4 -> Add constraint
```

Migration tools track which changes have already been executed and determine which pending changes must be applied.

### Benefits

- Repeatable database deployments.
- Consistency across environments.
- Auditable schema history.
- Controlled schema evolution.
- Integration with CI/CD pipelines.

**Interview takeaway:** Database migrations allow persistent database structures to evolve alongside application releases in a controlled and repeatable manner.

---

## 12. Flyway

Flyway is a database migration management tool.

It supports version-controlled migrations and tracks their execution in a database history table.

### Naming Convention

```text
V1__create_orders_table.sql
```

| Component | Meaning |
|---|---|
| V | Versioned migration |
| 1 | Migration version |
| __ | Version-description separator |
| create_orders_table | Migration description |
| .sql | SQL migration file |

Default Spring Boot migration location:

```text
src/main/resources/db/migration
```

Example migration:

```sql
CREATE TABLE orders (
    order_id VARCHAR(36) PRIMARY KEY,
    customer_id VARCHAR(100) NOT NULL
);
```

### Flyway Schema History

Flyway automatically maintains a table called:

```text
flyway_schema_history
```

It records information such as:

- Migration version.
- Description.
- Script name.
- Checksum.
- Installation timestamp.
- Execution time.
- Execution status.

Flyway uses this history to identify previously applied and pending migrations.

### Migration Checksums

A checksum is a calculated value derived from migration contents.

Flyway stores the checksum when a versioned SQL migration is executed.

During subsequent validation, Flyway compares the stored checksum with the checksum calculated from the current migration file.

```text
Previously Applied Migration
        |
        v
Stored Checksum

Current Migration File
        |
        v
Calculated Checksum

Stored Checksum != Calculated Checksum
        |
        v
Migration Validation Failure
```

This helps detect unintended modifications to previously executed migrations.

Once a versioned migration has been applied to a shared environment, avoid modifying its contents.

Instead, introduce a new migration.

```text
V1__create_orders_table.sql
V2__add_order_status.sql
```

Migration repair mechanisms should not be used simply to bypass unexplained checksum mismatches.

**Interview takeaway:** Flyway tracks executed migrations and uses checksums to protect the consistency of migration history.

---

## 13. Flyway vs Liquibase

Flyway and Liquibase are alternative database migration management tools.

| Feature | Flyway | Liquibase |
|---|---|---|
| Unit of change | Migration | Changeset |
| Common formats | SQL | XML, YAML, JSON, SQL |
| Tracking table | flyway_schema_history | DATABASECHANGELOG |
| Change identification | Migration version | ID, author and changelog path |
| Checksum validation | Supported | Supported |
| Rollback | Forward-fix or explicitly managed undo | Supports rollback definitions |
| Spring Boot integration | Yes | Yes |

### Flyway

Flyway is commonly used with SQL-first, versioned migrations.

It provides a straightforward approach when teams want explicit control over database-specific SQL.

### Liquibase

Liquibase supports structured changelogs and changesets.

Its structured change types can provide database abstraction and rollback capabilities for supported operations.

Not every Liquibase change can be automatically rolled back.

Liquibase also uses DATABASECHANGELOGLOCK to coordinate migration execution and prevent simultaneous Liquibase updates.

### Rollback vs Forward-Fix

A rollback attempts to reverse an existing database change.

A forward-fix introduces another migration to correct the problem.

For production systems containing important data, reversing schema changes can be risky. A carefully designed forward-fix may be preferable.

Rolling back application code and rolling back database schema changes are separate operations.

**Interview takeaway:** Both tools solve database migration management. The choice depends on team requirements, database portability, rollback strategy and migration complexity.

---

## 14. Flyway and Hibernate Startup Sequence

In a typical Spring Boot application using Flyway and Hibernate schema validation:

```text
Spring Boot Startup
        |
        v
Load Application Configuration
        |
        v
Configure DataSource
        |
        v
Flyway Validates Migration History
        |
        v
Flyway Executes Pending Migrations
        |
        v
Hibernate Initialises Entity Mappings
        |
        v
Hibernate Validates Database Schema
        |
        v
Application Ready
```

This ordering ensures that required database structures exist before Hibernate validates entity mappings.

If the database is unavailable, migration validation fails, or entity mappings are incompatible with the schema, application startup may fail.

**Interview takeaway:** Flyway manages schema evolution, while Hibernate manages object-relational persistence.

---

## 15. Database Constraints vs Application Validation

Application validation and database constraints provide complementary layers of protection.

| Application-Level Validation | Related Database Constraint |
|---|---|
| @NotNull | NOT NULL |
| @NotBlank | NOT NULL plus additional checks |
| @Size(max = 100) | VARCHAR(100) |
| Uniqueness validation | UNIQUE |
| Entity identifier | PRIMARY KEY |
| Relationship validation | FOREIGN KEY |

Application validation provides early and meaningful feedback to clients.

Database constraints protect data integrity even when data is written through another application, concurrent requests or direct SQL.

### Primary Key

A primary key uniquely identifies a database row.

PostgreSQL enforces uniqueness and non-nullability for primary key columns.

PostgreSQL also creates a supporting unique index for the primary key.

### NOT NULL vs @NotBlank

NOT NULL prevents a database column from containing NULL.

It does not prevent empty strings or whitespace-only strings.

Additional database constraints may be required to enforce rules equivalent to @NotBlank.

### UUID Storage

PostgreSQL supports a native UUID data type.

UUID values can also be stored using VARCHAR columns.

| VARCHAR(36) | Native UUID |
|---|---|
| Stores textual representation | Stores UUID value |
| Does not inherently validate UUID format | Validates UUID format |
| More storage overhead | Compact 16-byte representation |

Java's UUID type can be mapped to PostgreSQL's native UUID type.

**Interview takeaway:** Application validation alone is insufficient to guarantee database integrity. Critical invariants should also be enforced at the database level where appropriate.

---

## 16. Database Troubleshooting and Exception Chains

Framework exceptions frequently wrap lower-level exceptions.

Example:

```text
Failed to load ApplicationContext
        |
        v
Bean Initialisation Failure
        |
        v
Flyway Database Connection Failure
        |
        v
JDBC Connection Exception
        |
        v
java.net.ConnectException:
Connection refused
```

The top-level exception describes the failure at the framework level.

The underlying exception often identifies the actual cause.

### Common Database Errors

| Error | Possible Cause |
|---|---|
| Connection refused | Database unavailable or incorrect host/port |
| Authentication failed | Invalid database credentials |
| Connection pool timeout | No connection available within the configured timeout |
| Relation does not exist | Missing table or incorrect schema |
| Checksum mismatch | Applied migration differs from current migration file |
| Schema validation failure | Entity mapping and database schema mismatch |

### Infrastructure Troubleshooting Sequence

```text
Is Docker Engine running?
        |
        v
Is the database container running?
        |
        v
Is PostgreSQL ready to accept connections?
        |
        v
Are host, port and credentials correct?
        |
        v
Have database migrations succeeded?
        |
        v
Are entity mappings compatible with the schema?
```

Useful commands:

```bash
docker info
docker ps -a
docker logs <container-name>
docker exec <container-name> pg_isready
```

Spring can translate many persistence-related exceptions into its DataAccessException hierarchy.

**Interview takeaway:** Diagnose the underlying failure before modifying application code. Application startup failures may be caused by unavailable infrastructure rather than incorrect business logic.

---

## 17. Database Verification Using psql

psql is PostgreSQL's interactive command-line client.

Connect to PostgreSQL running inside a Docker container:

```bash
docker exec -it <container-name> \
  psql -U <username> -d <database-name>
```

Useful psql commands:

| Command | Purpose |
|---|---|
| `\dt` | List tables |
| `\d table_name` | Describe table structure |
| `\l` | List databases |
| `\q` | Exit psql |

Verify the current database and user:

```sql
SELECT current_database(), current_user;
```

Inspect Flyway migration history:

```sql
SELECT version, description, checksum, success
FROM flyway_schema_history;
```

Inspect business data:

```sql
SELECT * FROM orders;
```

Direct database verification provides evidence that migrations and persistence operations have produced the expected database state.

**Interview takeaway:** Application logs and successful API responses are useful, but direct database inspection can provide additional evidence of correct persistence behaviour.

---

## 18. Spring Context Tests and Database Infrastructure

### Application Context Test

```java
@SpringBootTest
class ApplicationTests {

    @Test
    void contextLoads() {
    }
}
```

Although this test does not contain explicit business assertions, it verifies that Spring can initialise the configured ApplicationContext.

Depending on configuration, this may include:

- Dependency injection.
- DataSource initialisation.
- Database connectivity.
- Flyway migrations.
- Hibernate initialisation.

A successful contextLoads() test does not prove that business functionality works correctly.

### Infrastructure Requirements

| Test Type | Spring Context | Real Database |
|---|---|---|
| Plain unit test | No | No |
| @WebMvcTest with mocked service | Partial | Usually no |
| @SpringBootTest | Full | Depends on configuration |
| Database integration test | Depends on test design | Yes |

### External Infrastructure Dependency

Tests that depend on a manually started database may fail when the required infrastructure is unavailable.

This creates problems involving:

- Test reproducibility.
- Developer onboarding.
- CI/CD execution.
- Test data isolation.

**Interview takeaway:** Introducing database dependencies can change the infrastructure requirements of existing tests, even when their test methods remain unchanged.

---

## 19. H2 vs Testcontainers

H2 provides a lightweight relational database suitable for certain testing scenarios.

Testcontainers allows automated tests to provision temporary instances of actual infrastructure technologies, such as PostgreSQL.

| H2 | PostgreSQL with Testcontainers |
|---|---|
| Lightweight database engine | Actual PostgreSQL instance |
| Can run inside the JVM | Runs using containers |
| Generally faster startup | Additional container startup overhead |
| SQL dialect differences possible | Same database engine as production |
| No Docker required | Compatible container runtime required |

Testing against the same database engine used in production reduces discrepancies involving:

- SQL dialects.
- Data types.
- Constraints.
- Transactions.
- Locking behaviour.
- Database-specific migrations.

### Testcontainers Conceptual Lifecycle

```text
Automated Test Starts
        |
        v
Provision PostgreSQL Container
        |
        v
Configure Application DataSource
        |
        v
Execute Database Migrations
        |
        v
Execute Integration Tests
        |
        v
Clean Up Test Infrastructure
```

Testcontainers helps make database integration tests reproducible without depending on a manually configured, long-running development database.

Test data isolation must still be managed appropriately, especially when multiple tests share the same container.

**Interview takeaway:** Testcontainers enables integration testing against real infrastructure, reducing differences between test and production environments.

---
# Java & Spring — Learning Checkpoint: JPA Entities and Repository Architecture

## 1. Domain Model vs JPA Entity

```text
API DTO <--> Domain Model <--> JPA Entity <--> Database
             Business rules    Persistence
```

| Domain Model | JPA Entity |
|---|---|
| Represents business concepts | Represents persistent data |
| Can be an immutable record | Normally a non-final class |
| Enforces business rules | Defines database mappings |
| Independent of persistence framework | Uses JPA annotations |

**Why separate them?**
- Keep business logic independent of persistence requirements.
- Preserve domain immutability.
- Allow database mappings to evolve separately.

**Trade-off:** Additional classes and object mapping.

**When not to separate?** Simple CRUD applications with minimal business logic may use JPA entities directly.

---

## 2. JPA Entity Design

```java
@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    @Column(name = "order_id", length = 36)
    private String orderId;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    protected OrderEntity() {}

    public OrderEntity(String orderId, OrderStatus status) {
        this.orderId = orderId;
        this.status = status;
    }

    public String getOrderId() {
        return orderId;
    }
}
```

### Why these design decisions?

| Decision | Reason |
|---|---|
| Non-final class | Standard JPA entity requirement; supports proxy-based mechanisms |
| Non-final persistent fields | Allows JPA to populate and manage entity state |
| Protected no-argument constructor | Allows JPA instantiation without exposing unrestricted construction |
| Public parameterized constructor | Allows application code to create populated objects |
| Private fields | Encapsulation |
| Public getters | Allow application code to read entity values |
| No public setters | Avoid unnecessary external mutation |
| `@Id` without `@GeneratedValue` | Application assigns the identifier |

### Why not use a Java record as an entity?

Records are final, have final component fields and do not satisfy standard JPA entity requirements.

### Entity Hydration

```text
Database row
     |
     v
Hibernate instantiates entity
using no-argument constructor
     |
     v
Populates persistent fields
```

Creating an entity using `new` does not insert a database row.

---

## 3. Encapsulation and JPA Access Strategies

### Why getters and setters instead of public fields?

```java
// Uncontrolled access
public int quantity;
```

```java
// Controlled access
private int quantity;

public void setQuantity(int quantity) {
    if (quantity < 0) {
        throw new IllegalArgumentException();
    }
    this.quantity = quantity;
}
```

Even public setters provide a place to enforce validation and change internal behaviour without changing the caller's method signature.

Prefer meaningful business methods over unrestricted setters when business rules exist.

```java
order.confirm();
```

Instead of:

```java
order.setStatus(CONFIRMED);
```

### Field Access vs Property Access

| Field Access | Property Access |
|---|---|
| JPA annotations on fields | JPA annotations on getters |
| JPA accesses fields directly | JPA uses property accessors |
| Public getters/setters unnecessary | Requires appropriate accessor methods |

**Key distinction:** JPA can populate private fields without public setters when field access is used.

A non-final field without a public setter is not necessarily immutable. A getter returning a mutable collection can also expose internal state.

---

## 4. Enum Persistence

```java
@Enumerated(EnumType.STRING)
private OrderStatus status;
```

| Status | ORDINAL | STRING |
|---|---|---|
| CREATED | 0 | CREATED |
| CONFIRMED | 1 | CONFIRMED |
| DISPATCHED | 2 | DISPATCHED |

Problem with ORDINAL:

```text
Before inserting a new enum constant:
1 = CONFIRMED

After inserting a new enum constant:
1 = INVENTORY_RESERVED
```

Existing database values may acquire incorrect meanings.

**Decision:** Prefer STRING for business states.

**Trade-off:** Renaming or removing enum constants may require a database migration.

---

## 5. Entity Lifecycle and Identity

```text
new Entity()
     |
     v
Transient
     |
     | persist()
     v
Managed ---- detach() ----> Detached
     |
     | remove()
     v
Removed
```

| State | Meaning |
|---|---|
| Transient | Not associated with a persistence context |
| Managed | Tracked by JPA |
| Detached | Previously managed, no longer tracked |
| Removed | Scheduled for deletion |

### Object Identity vs Database Identity

```java
var first = new OrderEntity("123", CREATED);
var second = new OrderEntity("123", CONFIRMED);
```

```text
Java Object A ----\
                   > Same database identity: 123
Java Object B ----/
```

Different Java objects can represent the same database row.

Creating a new entity with an existing identifier does not necessarily result in an INSERT.

Spring Data may use `merge()` for entities with application-assigned identifiers.

**Remember:** `save()` is not a guaranteed atomic database upsert.

---

## 6. Spring Beans vs JPA Entities

```text
Spring ApplicationContext       JPA Persistence Context
-------------------------       -----------------------
OrderService                    OrderEntity (ID: 123)
OrderRepository                 OrderEntity (ID: 456)
DataSource                      OrderEntity (ID: 789)
```

| Spring Bean | JPA Entity |
|---|---|
| Application dependency | Persistent data |
| Managed by Spring | Managed by JPA when attached |
| Singleton by default | Instances represent persistent identities |
| @Service, @Repository, @Bean | @Entity |

**Why is an entity not a Spring bean?**

An entity represents individual business data, not a shared application dependency.

Hibernate normally creates or manages entity instances independently of Spring's bean lifecycle.

---

## 7. SOLID Principles

| Principle | Meaning | Practical Example |
|---|---|---|
| S — Single Responsibility | One primary reason to change | Separate business logic and persistence |
| O — Open/Closed | Extend behaviour without modifying existing logic | Add a repository implementation |
| L — Liskov Substitution | Implementations preserve their contract | Repositories provide consistent behaviour |
| I — Interface Segregation | Avoid unnecessary interface dependencies | Expose only required repository operations |
| D — Dependency Inversion | Depend on abstractions | Service depends on repository interface |

### DIP vs DI vs Polymorphism

```java
public class OrderService {

    private final OrderRepository repository;

    public OrderService(OrderRepository repository) {
        this.repository = repository;
    }
}
```

```java
new OrderService(new InMemoryOrderRepository());
```

| Concept | What it achieves |
|---|---|
| Dependency Inversion | Service depends on an abstraction |
| Dependency Injection | Dependency is supplied externally |
| Polymorphism | Different implementations work through the same interface |

DIP is a design principle.
DI is a wiring technique.
Polymorphism is a language capability.

---

## 8. Interface vs Abstract Class

| Feature | Interface | Abstract Class |
|---|---|---|
| Common contract | Yes | Yes |
| Implemented methods | Yes | Yes |
| Instance state | No | Yes |
| Constructor | No | Yes |
| Multiple inheritance of type | Yes | No |
| Direct instantiation | No | No |

**Choose an interface** when unrelated implementations need to fulfil a common contract.

**Choose an abstract class** when related implementations need shared state, constructors or common implementation.

### Interface Method Types

| Method | Implementation required from concrete class? |
|---|---|
| Abstract | Yes, unless already inherited |
| Default (Java 8) | No, normally inherited |
| Static (Java 8) | No |
| Private (Java 9) | No |

Interface fields are implicitly `public static final`.

---

## 9. Interface Implementation and Inheritance Rules

```java
interface Animal {
    void eat();
    void sleep();
}

interface Pet extends Animal {
    void play();
}
```

```text
Animal (interface)
    eat()
    sleep()
      ^
      | extends
      |
Pet (interface)
    play()
      ^
      | implements
      |
Dog (concrete class)
    Must satisfy eat(), sleep(), play()
```

| Relationship | Keyword | Must implement outstanding abstract methods? |
|---|---|---|
| Concrete class to interface | implements | Yes |
| Abstract class to interface | implements | No |
| Interface to interface | extends | No |
| Concrete class to abstract class | extends | Yes |

A concrete class cannot have outstanding abstract methods.

A class can implement multiple interfaces but extend only one class.

An interface can extend multiple interfaces.

`@Override` provides compile-time verification that a method correctly overrides or implements an inherited method.

---

## 10. Inheritance vs Composition vs Delegation

### Inheritance — IS-A

```java
class Dog implements Animal {
    // Implements Animal's contract
}
```

### Composition — HAS-A

```java
class NotificationService {
    private final EmailClient emailClient;

    NotificationService(EmailClient emailClient) {
        this.emailClient = emailClient;
    }

    void notifyCustomer(String message) {
        emailClient.send(message);
    }
}
```

```text
NotificationService
         |
         | delegates send()
         v
     EmailClient
```

| Inheritance | Composition |
|---|---|
| Establishes subtype relationship | Establishes collaboration |
| Can inherit behaviour | Reuses behaviour through delegation |
| IS-A | HAS-A |

**Favour composition over inheritance:**

Do not inherit a type merely to use its functionality.

A notification service is not an email client.
It uses an email client.

---

## 11. Spring Data JPA Repository Internals

```java
public interface SimOrderJpaRepository
        extends JpaRepository<SimOrderEntity, String> {
}
```

```text
JpaRepository<EntityType, IdentifierType>
```

Why is no implementation required?

Because the child is also an interface.

Who implements the methods?

```text
Spring Data discovers interface
              |
              v
Creates repository proxy (Spring bean)
              |
              v
SimpleJpaRepository (standard CRUD)
              |
              v
EntityManager / Hibernate
              |
              v
Database
```

Spring Data provides operations such as `save()`, `findById()`,
`deleteById()`, `findAll()` and `count()`.

An ordinary Java class implementing this interface does not
automatically inherit Spring Data's generated implementation.

**Key distinction:** Automatic repository implementation is a
Spring Data feature, not a Java interface feature.

---

## 12. Repository Architecture and Adapter Pattern

```text
                  OrderService
                       |
                       v
                OrderRepository
                 (Our contract)
                  ^         ^
                  |         |
            implements   implements
                  |         |
      InMemoryOrder     PostgresOrder
      Repository        Repository
           |                 |
           v                 | delegates
    ConcurrentHashMap        v
                    SimOrderJpaRepository
                             |
                             | extends
                             v
                       JpaRepository
```

| Component | Responsibility |
|---|---|
| OrderRepository | What our application needs |
| SimOrderJpaRepository | What Spring Data provides |
| PostgresOrderRepository | How we fulfil our needs using Spring Data |

### Why introduce OrderRepository?

```java
public interface OrderRepository {
    void save(SimOrder order);
    Optional<SimOrder> findById(String orderId);
}
```

- Service remains independent of concrete storage implementations.
- Exposes only application-required operations.
- Supports interchangeable implementations.

This applies Dependency Inversion and Interface Segregation.

### Why composition inside PostgresOrderRepository?

```java
public class PostgresOrderRepository
        implements OrderRepository {

    private final SimOrderJpaRepository jpaRepository;

    // Constructor and repository methods
}
```

Why not implement both interfaces?

```java
// Invalid with our current contracts
class PostgresOrderRepository
    implements OrderRepository, SimOrderJpaRepository {
}
```

Three reasons:

1. Must satisfy all outstanding abstract method requirements.
2. Method contracts are incompatible.
3. No need to expose the entire Spring Data repository contract.

Example of incompatible return types:

```java
// Application contract
Optional<SimOrder> findById(String id);

// Spring Data contract
Optional<SimOrderEntity> findById(String id);
```

Java cannot overload methods solely by return type.

### Adapter Pattern

```text
SimOrder
    |
    | Convert
    v
SimOrderEntity
    |
    | Delegate
    v
Spring Data Repository
```

The adapter bridges incompatible contracts and object representations
while reusing existing functionality.

### Keep the Architectural Decisions Separate

| Decision | Problem Solved |
|---|---|
| Custom repository interface | Decouples service from persistence implementation |
| Composition | Reuses existing repository functionality |
| Adapter pattern | Bridges incompatible contracts and models |

Changing JPA to JDBC would not affect OrderService because of
the custom repository interface, regardless of how its
implementations are internally designed.

**Trade-off:** This architecture introduces additional mapping
and abstraction. Direct use of Spring Data repositories may
be sufficient for simple CRUD applications.

---

## 13. Multiple Spring Bean Implementations

```text
OrderService requests OrderRepository
                     |
              Spring resolves
                /         \
       InMemory bean    Postgres bean
```

If Spring cannot select a unique candidate, dependency resolution fails.

| Solution | When to use |
|---|---|
| Register only one implementation | Only one should be active |
| @Primary | One implementation is the default |
| @Qualifier | Explicitly select an implementation |
| @Profile | Environment-specific implementations |

A class does not need to be a Spring bean to be instantiated
manually in a test.

**Design choice:** Keep only the required production repository
registered unless multiple active implementations are needed.

---

# Java & Spring — Learning Checkpoint: Testcontainers and Integration Testing

## 1. Testing Strategy and Infrastructure Fidelity

```text
Unit tests          → Individual business logic
Integration tests   → Real components working together
API integration     → HTTP + business logic + persistence
```

| Approach | Best suited for | Limitation |
|---|---|---|
| Mockito | Isolated behaviour | Does not verify real infrastructure |
| In-memory repository | Business workflows | No SQL or database transactions |
| H2 | Lightweight database testing | Behaviour differs from PostgreSQL |
| Testcontainers | Real infrastructure testing | Docker dependency and startup cost |

**Decision:** Use PostgreSQL Testcontainers because database-specific
transactions, constraints and locking behaviour matter to our application.

Mocks complement integration tests; they do not replace them.

---

## 2. Testcontainers Lifecycle

Testcontainers provisions disposable infrastructure through Docker.

```text
Spring Test Context
        ↓
Testcontainers
        ↓
Docker Engine
        ↓
Temporary PostgreSQL
        ↓
Flyway migrations
        ↓
Integration tests
```

Benefits:
- No manually provisioned test database.
- Same database engine as the application.
- Dynamically allocated host ports.
- Isolation from development data.
- Reproducible local and CI testing.

Docker must still be running.

**Lifecycle decision:** Spring-managed container beans rather than
JUnit-managed containers, allowing the container lifecycle to align
with the Spring application context.

---

## 3. Test Configuration and Bean Registration

```java
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer("postgres:17");
    }
}
```

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderPersistenceIntegrationTest {
}
```

| Annotation | Responsibility |
|---|---|
| @SpringBootTest | Loads the full application context |
| @TestConfiguration | Defines test-specific configuration |
| @Import | Includes additional configuration |
| @Bean | Registers a method's returned object as a bean |
| @ServiceConnection | Supplies infrastructure connection details |

@Bean is useful when registering third-party classes that we cannot
annotate with @Component.

---

## 4. Configuration Method Proxying

```java
@Bean
Engine engine() {
    return new Engine();
}

@Bean
Car car() {
    return new Car(engine());
}
```

With proxyBeanMethods = true:

```text
Spring-managed Engine ──→ Car
       Object A           uses Object A
```

With proxyBeanMethods = false:

```text
Spring-managed Engine     Car
       Object A           uses Object B
```

Without proxying, a direct method call behaves like ordinary Java
and creates another Engine instance.

Preferred alternative:

```java
@Bean
Car car(Engine engine) {
    return new Car(engine);
}
```

Spring injects the managed dependency through the method parameter.

**Decision:** Disable configuration method proxying when direct
inter-bean method interception is unnecessary.

This setting has nothing to do with database isolation or
whether Spring beans are singletons.

---

## 5. @ServiceConnection vs @DynamicPropertySource

```text
PostgreSQLContainer
        ↓
@ServiceConnection
        ↓
JdbcConnectionDetails
        ↓
DataSource auto-configuration
        ↓
Test PostgreSQL
```

Service connection details take precedence over corresponding
connection properties during supported auto-configuration.

The original application.properties values are not modified.

Other application settings, such as Hibernate schema validation,
continue to apply.

Alternative:

```java
@DynamicPropertySource
static void configureDatabase(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", container::getJdbcUrl);
    registry.add("spring.datasource.username", container::getUsername);
    registry.add("spring.datasource.password", container::getPassword);
}
```

| @ServiceConnection | @DynamicPropertySource |
|---|---|
| Automatic connection details | Explicit property registration |
| Less boilerplate | Greater flexibility |
| Supported infrastructure types | Arbitrary dynamic properties |

@ServiceConnection is not PostgreSQL-specific.
It also supports services such as RabbitMQ, Kafka, Redis and MongoDB.

**Decision:** Use @ServiceConnection without duplicating application
properties or introducing an unnecessary test profile.

---

## 6. Independent Database Verification

```text
Feature execution               Verification

OrderService                    JUnit
     ↓                            ↓
Repository                     JdbcTemplate
     ↓                            ↓
Hibernate                      Direct SQL
     ↓                            ↓
         Real PostgreSQL
```

Example:

```java
CreateOrderResponse response = orderService.createOrder(request);

String status = jdbcTemplate.queryForObject(
    "SELECT status FROM sim_orders WHERE order_id = ?",
    String.class,
    response.orderId()
);

assertEquals("CREATED", status);
```

Why not only verify the service response?

A service could return a successful response without actually
persisting the changes.

Why not only retrieve through the same repository?

Incorrect write and read mappings could potentially conceal
each other's mistakes.

**Decision:** Verify important persisted values independently
using SQL.

Trade-off: Tests become coupled to the database schema.

### JdbcTemplate methods

| Method | Purpose |
|---|---|
| queryForObject() | Retrieve one mapped result |
| queryForMap() | Retrieve one row as Map<String, Object> |
| update() | Execute INSERT, UPDATE or DELETE |

JdbcTemplate handles JDBC resource management, parameter binding
and SQL exception translation.

---

## 7. Test Infrastructure vs Test Data Isolation

These are separate problems.

Infrastructure isolation:
Development PostgreSQL != Test PostgreSQL

Data isolation:
Test A must not influence Test B.

A shared Testcontainers database can accumulate records
across test methods.

| Strategy | Advantage | Trade-off |
|---|---|---|
| @Transactional rollback | Convenient and fast | Can mask missing application transactions |
| Explicit SQL cleanup | Preserves application transaction boundaries | Cleanup must be maintained |
| Fresh container per test | Strong isolation | Expensive startup |

Our approach:

```java
@BeforeEach
void cleanDatabase() {
    jdbcTemplate.update("DELETE FROM sim_orders");
}
```

**Decision:** Explicit cleanup because upcoming transaction and
concurrency tests must exercise real application transaction
boundaries.

Important:
- Cleanup must target only the dedicated test database.
- Tests must establish their own prerequisites.
- Shared database cleanup requires coordination if tests run in parallel.
- Foreign-key relationships must be considered as the schema grows.

---

## 8. Transactional Tests Can Hide Defects

Without a test-managed transaction:

```text
Test
  ↓
Service
  ↓
Application transaction boundaries
  ↓
Committed database state
```

With @Transactional on the test:

```text
BEGIN test transaction
    Service operation A
    Service operation B
ROLLBACK
```

The surrounding test transaction could make operations appear
atomic even when the application itself lacks the necessary
transaction boundary.

It may also defer Hibernate writes until flushing.

**Decision:** Avoid test-level @Transactional for tests intended
to verify actual commits, rollbacks and concurrent operations.

Transactional tests remain useful when these behaviours are
not the subject of the test.

---

## 9. Negative Testing and Side Effects

A failed operation should be tested for both:

1. Expected exception.
2. Absence of unwanted persisted changes.

```java
assertThrows(
    InvalidOrderStateTransitionException.class,
    () -> orderService.reserveInventory(orderId)
);

assertEquals("INVENTORY_RESERVED", persistedStatus);
```

Domain validation is not the same as transaction rollback.

Domain validation:
Reject operation before database modification.

Transaction rollback:
Undo uncommitted modifications after a failure.

A test that verifies an exception before any write occurs
does not prove that transaction rollback works.

---

## 10. DELETE vs TRUNCATE in PostgreSQL

| DELETE | TRUNCATE |
|---|---|
| Supports WHERE | Removes all rows |
| Row-level deletion | Empties the table |
| Generally less restrictive locking | ACCESS EXCLUSIVE lock |
| Slower for large datasets | Generally faster for large datasets |

Both support transaction rollback in PostgreSQL.

**Decision:** DELETE for our small test dataset.
Avoid unnecessary optimisation.

---

## 11. Application Startup vs Feature Verification

contextLoads():
Verifies application context initialization, bean wiring,
database connectivity and schema initialization.

Feature integration test:
Verifies actual business operations and persisted results.

A successful application startup does not prove that
the implemented business features work correctly.

A test should represent one behaviour, not necessarily
one assertion.

# Java & Spring — Learning Checkpoint: API Integration Testing and Java Fundamentals

## 1. Spring Boot API Testing Strategies

| Approach | Application context | Real business components | Real HTTP network |
|---|---|---|---|
| @WebMvcTest | MVC slice | Usually mocked | No |
| @SpringBootTest + @AutoConfigureMockMvc | Full | Yes | No |
| @SpringBootTest(webEnvironment = RANDOM_PORT) | Full | Yes | Yes |

### Our choice

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)

Request execution:

MockMvc
↓
Spring MVC / Validation
↓
Controller
↓
Service / Domain
↓
Repository
↓
Hibernate / JDBC
↓
PostgreSQL

MockMvc simulates servlet requests without requiring a running HTTP server.

Despite its name, MockMvc does not imply that business components are mocked.

Why choose it?
- Tests the actual application layers together.
- Verifies serialization, validation and exception handling.
- Avoids starting an HTTP server.
- Works with real PostgreSQL through Testcontainers.

Limitation: Does not verify actual network communication.

Use RANDOM_PORT when real HTTP communication is important.


## 2. MockMvc, MvcResult and JsonPath

MockMvc executes simulated HTTP requests.

```java
MvcResult result = mockMvc.perform(post("/api/orders")
        .contentType(MediaType.APPLICATION_JSON)
        .content(requestBody))
    .andExpect(status().isCreated())
    .andReturn();
```

MvcResult provides access to the executed request, response,
handler and resolved exception.

```java
String responseBody = result.getResponse()
        .getContentAsString();

String orderId = JsonPath.read(responseBody, "$.orderId");
```

JSONPath:
- $ represents the root document.
- $.orderId accesses the orderId property.

JsonPath vs Jackson:
- JsonPath: extract individual properties.
- Jackson: deserialize complete JSON objects.

Choose JsonPath for targeted extraction without creating
unnecessary DTO objects.

Trade-off: JSONPath expressions are validated at runtime.


## 3. Testing the External API Contract

Raw JSON:

```java
String requestBody = """
        {
            "customerId": "customer-101",
            "simType": "PHYSICAL",
            "planCode": "PLAN-5G"
        }
        """;
```

Alternative: construct a Java DTO and serialize it using Jackson.

Why choose raw JSON?
- Makes the external API contract explicit.
- Independent of the internal DTO definition.
- Can detect accidental changes to API property names.

Trade-off:
- Manual JSON construction becomes cumbersome for large payloads.
- Serialization handles escaping more reliably.


## 4. URI Template Variables

Prefer:

```java
get("/api/orders/{orderId}", orderId)
```

Over:

```java
get("/api/orders/" + orderId)
```

Benefits:
- Separates the URI structure from its arguments.
- Supports multiple path variables.
- Handles URI encoding during expansion.


## 5. API Error Contracts

HTTP 400 Bad Request:
- Request input violates validation requirements.
- Example: empty customerId.

HTTP 409 Conflict:
- Request conflicts with the current resource state.
- Example: activating an order in CREATED status.

Machine-readable error response:

```json
{
    "error": "INVALID_ORDER_STATE_TRANSITION",
    "message": "Order cannot be activated from CREATED"
}
```

Prefer asserting stable error codes rather than exact
human-readable messages.

Clients can make decisions based on error codes without
parsing exception messages.

Negative API tests should verify both:
- Expected HTTP error response.
- Absence of unwanted database changes.


## 6. Test Helpers vs @BeforeEach

@BeforeEach:
- Setup required by every test.
- Example: cleaning database records.

Private helper:
- Setup required by specific test scenarios.
- Example: creating an order before testing retrieval.

```java
private String createTestOrder(String customerId)
        throws Exception {
    // Create order through API and return generated ID.
}
```

Test structure:

```java
// Arrange
String orderId = createTestOrder("customer-103");

// Act and Assert
mockMvc.perform(post("/api/orders/{orderId}/activate", orderId))
        .andExpect(status().isConflict());
```

Design principle:
Extract repeated setup logic, but keep the primary behaviour
under test explicit.

Do not create test data automatically when some tests
require an empty database.

Tests must not depend on another test's execution order.


## 7. Normal Imports vs Static Imports

Normal import makes a type accessible by its simple name.

```java
import org.junit.jupiter.api.Assertions;

Assertions.assertEquals(expected, actual);
```

Static import makes a static member accessible without
qualifying it with its class name.

```java
import static org.junit.jupiter.api.Assertions.assertEquals;

assertEquals(expected, actual);
```

Both invoke the same underlying method.

Static imports support static methods and fields.

```java
import static org.springframework.http.MediaType.APPLICATION_JSON;
```

Why use static imports?
- Improves readability in JUnit, Mockito and MockMvc.
- Reduces repetitive class names.

Trade-off: excessive static imports can obscure the origin
of methods and fields.

Imports do not change runtime behaviour or performance.


## 8. Static Fields vs Instance Fields

```java
class Employee {
    static String companyName = "Telecom";
    String employeeName;
}
```

Conceptual illustration:

Employee class
companyName = "Telecom"  ← Shared
|
+----+----+
|         |
Employee A  Employee B
name=John   name=Alex

Static field:
- One shared field per loaded class.
- Changing it affects the shared value visible to all instances.

Instance field:
- Separate storage for each object.
- Different objects can hold different values.

Prefer accessing static members through the class name.

Static does not imply immutability or thread safety.


## 9. Static Methods vs Instance Methods

```java
class Employee {
    static String companyName;
    String employeeName;

    static String getCompanyName() {
        return companyName;
    }

    String getEmployeeName() {
        return this.employeeName;
    }
}
```

Static method:
- No object required.
- No implicit this reference.
- Cannot directly access instance fields.

Instance method:
- Requires an object.
- Has an implicit this reference.
- Can access instance and static members.

Important:
Both static and instance methods share their method code.
Java does not duplicate instance method code for every object.

e1.getEmployeeName() → this refers to e1
e2.getEmployeeName() → this refers to e2

Static methods can access instance members if an object
reference is explicitly supplied.

Static methods are hidden, not overridden.


## 10. The final Keyword

| Declaration | Meaning |
|---|---|
| final field | Cannot be reassigned |
| final method | Cannot be overridden or hidden |
| final class | Cannot be extended |

Combining static and final:

| Field declaration | Shared | Reassignable |
|---|---|---|
| String name | No | Yes |
| final String employeeId | No | No |
| static String companyName | Yes | Yes |
| static final int MAX_EMPLOYEES | Yes | No |

static and final are independent concepts.

A static final method:
- Requires no object context.
- Cannot be hidden by a subclass.

Java constant naming convention:

```java
private static final int MAX_RETRIES = 3;
```


## 11. Final Reference vs Object Immutability

```java
static final List<String> EMPLOYEES = new ArrayList<>();
```

Allowed:

```java
EMPLOYEES.add("John");
```

Not allowed:

```java
EMPLOYEES = new ArrayList<>();
```

Illustration:

final reference ───────→ Mutable ArrayList
Fixed                  Contents can change

final prevents reference reassignment.
It does not make the referenced object immutable.

An unmodifiable list:

```java
static final List<String> EMPLOYEES =
        List.of("John", "Alex");
```

List.of prevents structural modification.
It does not guarantee deep immutability of mutable elements.

Project example:

```java
private final OrderRepository orderRepository;
```

Why final but not static?
- Dependency cannot be reassigned after construction.
- Each service instance can receive its own dependency.
- Supports constructor injection and independent testing.


## 12. Java Text Blocks and String Formatting

Text blocks were introduced in Java 15.

```java
String json = """
        {
            "customerId": "customer-101"
        }
        """;
```

Useful for JSON, SQL, XML and other multiline strings.

String.formatted():

```java
String message = "Customer: %s".formatted(customerId);
```

Common format specifiers:

| Specifier | Meaning |
|---|---|
| %s | String representation |
| %d | Decimal integer |
| %f | Floating-point number |
| %.2f | Two decimal places |
| %% | Literal percentage sign |

Kotlin equivalent:

```kotlin
val message = "Customer: $customerId"
```

String formatting does not automatically escape JSON values.
Prefer serialization for arbitrary or complex input.


## 13. Java Numeric Literals

| Literal | Type |
|---|---|
| 0 | int |
| 0L | long |
| 0.0 | double |
| 0.0F | float |

PostgreSQL COUNT(*) returns BIGINT.

```java
Long orderCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM sim_orders",
        Long.class
);

assertEquals(0L, orderCount);
```

Use matching numerical types to avoid unintended
type conversions or assertion overload selection.


## 14. Maven Regression Testing

```bash
./mvnw test
```

Compiles as necessary and executes tests.

```bash
./mvnw clean test
```

Removes previous build output before recompiling and testing.

Simplified lifecycle:

clean
↓
compile
↓
test-compile
↓
test (Maven Surefire)

Use targeted tests during development for fast feedback.
Use the complete regression suite at implementation
and refactoring milestones.

# Java & Spring — Learning Checkpoint: Docker Compose and Configuration Management

## 1. Container Lifecycle vs Data Lifecycle

A container's writable layer survives a stop/start but is lost
when the container is removed.

A named volume exists independently of the container.

```text
Original container ──┐
                     ├── Named volume (database files)
Replacement container┘
```

A replacement container can access existing data by mounting
the same named volume.

- Container restart ≠ container replacement.
- Data persistence ≠ data backup.
- Never run two independent PostgreSQL instances against
  the same database data directory simultaneously.

## 2. Docker Compose — Declarative Infrastructure

`docker run` describes how to start an individual container.

Docker Compose describes the desired infrastructure in a
version-controlled YAML configuration.

```yaml
services:
  postgres:
    image: postgres:17
    ports:
      - "127.0.0.1:5432:5432"
    volumes:
      - postgres-data:/var/lib/postgresql/data
```

Why Compose?

- Reproducible infrastructure.
- Easier developer onboarding.
- Centralized configuration.
- Management of multiple services and networks.

Compose manages infrastructure configuration but does not
automatically guarantee production readiness or high availability.

## 3. Managed vs External Named Volumes

```yaml
volumes:
  postgres-data:
    name: sim-order-postgres-data
    external: true
```

| Operation | Managed volume | External volume |
|---|---|---|
| Compose up | Creates if missing | Must already exist |
| Compose down | Retained | Retained |
| Compose down -v | Removed | Retained |

We chose an external volume to separate database storage
ownership from the Compose project lifecycle.

Trade-off: the volume must be provisioned separately.

```bash
docker volume create sim-order-postgres-data
```

External volumes are not protected against explicit deletion
using Docker volume management commands.

## 4. Port Binding and Network Exposure

```yaml
ports:
  - "127.0.0.1:5432:5432"
```

Format:

```text
Host IP : Host port : Container port
```

Binding to 127.0.0.1 restricts published database access
to the local host.

Publishing only `5432:5432` normally binds the port to all
host interfaces.

Expose infrastructure only where access is required.

## 5. Externalized Configuration

Avoid hardcoding environment-specific configuration and
credentials inside application code.

```properties
spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME}
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}
```

Benefits:

- Build once, deploy across environments.
- Change configuration without rebuilding the application.
- Separate credentials from source code.

Externalized configuration is not the same as encrypted
secret storage.

Production systems should use appropriate secret management.

## 6. .env vs .env.example

| File | Purpose | Git |
|---|---|---|
| .env | Actual local configuration | Ignored |
| .env.example | Required configuration template | Committed |

```bash
cp .env.example .env
```

Docker Compose automatically reads `.env` for interpolation.

Spring Boot does not automatically read `.env`.

`.env.example` is not consumed automatically by either tool.
It exists for documentation and developer onboarding.

Adding a file to `.gitignore` does not remove credentials
that were previously committed to Git history.

## 7. Docker Compose Variable Interpolation

| Syntax | Behaviour |
|---|---|
| ${VAR} | Substitute value |
| ${VAR:-default} | Default if unset or empty |
| ${VAR-default} | Default if unset |
| ${VAR:?message} | Fail if unset or empty |
| ${VAR?message} | Fail if unset |

Example:

```yaml
POSTGRES_PASSWORD: ${DB_PASSWORD:?DB_PASSWORD must be set}
```

The `:?` operator triggers the failure.
The remaining text is the custom error message.

This implements fail-fast configuration validation.

Do not confuse Compose and Spring placeholder syntax:

```text
Compose: ${DB_HOST:-localhost}
Spring:  ${DB_HOST:localhost}
```

## 8. Environment Variables and Process Inheritance

A shell variable is not automatically available to child
processes unless exported.

```bash
set -a
source .env
set +a

./mvnw spring-boot:run
```

```text
Shell
  └── Maven
        └── Spring Boot JVM
```

- set -a: automatically export subsequently assigned variables.
- source: execute the file in the current shell.
- set +a: disable automatic exporting.

Only source trusted, shell-compatible files.

IntelliJ run configurations provide environment variables
to the launched process independently of terminal configuration.

When execution is delegated to Maven, verify which run
configuration actually launches the application.

## 9. Configuration Precedence

Configuration may come from multiple sources.

Simplified Spring Boot precedence (highest first):

```text
Command-line arguments
        ↓
Java system properties
        ↓
OS environment variables
        ↓
application.properties
```

Docker Compose shell environment variables can also override
values supplied through `.env`.

When troubleshooting configuration, check the effective
configuration and the actual process receiving it.

## 10. PostgreSQL Initialization vs Runtime Configuration

The PostgreSQL Docker image uses:

- POSTGRES_DB
- POSTGRES_USER
- POSTGRES_PASSWORD

These initialize the database when the data directory is empty.

Changing these variables does not automatically change existing
database users, passwords or databases in a persisted volume.

Existing credentials must be changed through appropriate
database administration operations.

## 11. Smoke Tests vs Regression Tests

Smoke test:
Quick verification of essential functionality following an
infrastructure change or deployment.

Regression test:
Verification that previously implemented functionality
continues to work after changes.

Our infrastructure verification strategy:

- Verify persisted records survive container replacement.
- Verify application connectivity through the REST API.
- Stop the development database.
- Remove local database environment variables.
- Run the complete automated test suite.

Testcontainers and @ServiceConnection allow integration
tests to provision their own database infrastructure.

This reduces environmental dependencies and supports
reproducible CI/CD execution.

# Java & Spring — Learning Checkpoint: Open Session in View (OSIV)

## 1. Lazy Loading

Hibernate can defer loading associated entities until their
data is actually required.

Consider an order associated with a customer:

```java
@Entity
public class SimOrderEntity {

    @Id
    private String orderId;

    @ManyToOne(fetch = FetchType.LAZY)
    private CustomerEntity customer;
}
```

Illustration:

```text
SimOrderEntity                 CustomerEntity
+------------------+           +------------------+
| orderId: 101     |           | customerId: 501  |
| customer: 501    |---------->| name: Alex       |
| status: CREATED  |           | email: ...       |
+------------------+           +------------------+
    Loaded first                Loaded when needed
```

```java
SimOrderEntity order = repository.findById(orderId)
        .orElseThrow();

// Customer details may not have been loaded yet.

String name = order.getCustomer().getName();

// Hibernate may execute an additional SQL query.
```

Lazy loading avoids retrieving unnecessary associated data.

However, loading an unfetched relationship normally requires
an available persistence context.

## 2. Open Session in View (OSIV)

OSIV keeps the persistence context open throughout web
request processing, even after the service transaction ends.

Spring Boot enables it by default in typical JPA web
applications.

### OSIV Enabled

```text
HTTP request
     |
     v
Controller                 |
     |                     |
     v                     | Persistence
Service                    | context
     |                     | remains
     v                     | OPEN
Repository                 |
     |                     |
     v                     |
Transaction ends           |
     |                     |
     v                     |
Controller / JSON          |
serialization              |
     |                     |
     | Additional SQL      |
     | queries possible    |
     v                     |
HTTP response              |
                           v
                    Context closes
```

Benefit:
Unloaded relationships can still be retrieved after the
service transaction has completed.

Drawback:
Database queries may occur outside the intended transaction
boundary, including during JSON serialization.

An open persistence context does not mean that a database
transaction remains active throughout the entire request.

### OSIV Disabled

Assuming a service-level transaction:

```text
HTTP request
     |
     v
Controller
     |
     v
Service              <--- Persistence context opens
     |                         |
     v                         | OPEN
Repository                     |
     |                         |
     v                         |
Transaction ends     <--- Persistence context closes
     |
     v
Controller / JSON
serialization
     |
     v
HTTP response
```

Accessing an unfetched relationship after the persistence
context closes may cause:

LazyInitializationException

Already loaded data remains accessible.

## 3. Why Disable OSIV?

OSIV provides convenience but can hide inefficient or
unexpected database access.

Consider retrieving 100 orders and accessing their associated
customer details during response serialization.

```sql
SELECT * FROM sim_orders;

SELECT * FROM customers WHERE id = 1;
SELECT * FROM customers WHERE id = 2;
SELECT * FROM customers WHERE id = 3;
-- Additional queries...
```

This is known as the N+1 query problem.

```text
Uncontrolled lazy loading:

1 query to retrieve orders
+
100 queries to retrieve customers
=
101 queries


Explicit fetch join:

1 query to retrieve orders and customers
=
1 query
```

Illustrative example assuming 100 distinct customers,
without caching or batch fetching.

OSIV does not directly cause the N+1 problem, and disabling
OSIV alone does not solve it.

Appropriate fetching strategies are still required.

### Trade-offs

| OSIV enabled | OSIV disabled |
|---|---|
| Convenient lazy loading | Explicit data retrieval |
| Queries may occur outside service transactions | Better control over transaction boundaries |
| Can hide inefficient queries | Unfetched relationships must be handled deliberately |
| Less predictable database access | More predictable database access |

## 4. Preferred Approach — Transaction Boundaries and DTOs

Retrieve the required data within the service transaction
and return an independent DTO.

Illustrative example:

```java
@Transactional(readOnly = true)
public OrderResponse getOrder(String orderId) {

    SimOrderEntity order =
            repository.findById(orderId).orElseThrow();

    return new OrderResponse(
        order.getOrderId(),
        order.getCustomer().getName()
    );
}
```

The customer details are accessed while the persistence
context is still available.

The controller receives the required values rather than
a Hibernate-managed entity.

This prevents response serialization from triggering
additional lazy-loading queries through that entity.

For collections of orders, consider appropriate fetching
strategies such as:

- Fetch joins
- Entity graphs
- DTO projections
- Batch fetching

## 5. Relevance to Our Project

Our existing architecture separates persistence entities,
domain models and API response DTOs.

```text
+--------------------------+
|       PostgreSQL         |
+--------------------------+
             |
             v
+--------------------------+
|      SimOrderEntity      |
| Persistence representation|
+--------------------------+
             |
             v
+--------------------------+
|         SimOrder         |
| Independent domain model |
+--------------------------+
             |
             v
+--------------------------+
|      OrderResponse       |
|     API response DTO     |
+--------------------------+
             |
             v
+--------------------------+
|       JSON response      |
| No Hibernate dependency  |
+--------------------------+
```

We do not expose JPA entities directly through our REST API.

Our current entity also has no lazy-loaded relationships.

Therefore, OSIV provides little benefit to our current
implementation.

Recommended configuration:

```properties
spring.jpa.open-in-view=false
```

Architectural decision:
Prefer explicit transaction boundaries and deliberate
database access over implicit lazy loading throughout
an HTTP request.

Implementation deferred to Sprint 4, alongside transaction
management and database concurrency.

---

# Java & Spring — Learning Checkpoint: Transactions, Concurrency and Data Integrity

## 1. Inventory Modelling and Database Design

Our inventory reservation involves three database tables:

| Table | Responsibility |
|---|---|
| sim_orders | Order lifecycle |
| sim_inventory | Available stock by SIM type |
| inventory_reservations | Records inventory allocated to orders |

Important database constraints:

- UNIQUE(order_id): Prevent multiple reservations for one order.
- CHECK(available_quantity >= 0): Prevent negative inventory.
- CHECK(quantity > 0): Prevent invalid reservation quantities.
- Foreign keys: Ensure referenced orders and inventory exist.

### Natural Key vs Surrogate Key

| Natural Key | Surrogate Key |
|---|---|
| Meaningful business identifier | Artificial identifier |
| Example: simType | Example: generated UUID |
| May change if business meaning changes | Independent of business meaning |

We use simType as the inventory primary key because it
uniquely identifies each inventory category in our current model.

### Foreign Keys vs JPA Associations

A database foreign key does not require a JPA relationship
such as @ManyToOne.

We store orderId and simType directly in reservation entities
to avoid unnecessary coupling between persistence models.

Trade-off: Related entities must be retrieved explicitly.

### Instant vs LocalDateTime

- Instant: Represents a specific point on the UTC timeline.
- LocalDateTime: Represents a date and time without timezone information.

We use Instant for reservation timestamps because events
must be unambiguously identifiable across timezones.

### Flyway Lessons

- Versioned seed migrations execute once, not on every startup.
- Migration filenames require the double underscore separator.
- Enable strict migration naming validation:

```properties
spring.flyway.validate-migration-naming=true
```

## 2. ACID and Transaction Management

Inventory reservation requires three operations:

1. Deduct available inventory.
2. Create a reservation record.
3. Update order status.

All three must succeed or all three must roll back.

| ACID | Meaning |
|---|---|
| Atomicity | All operations succeed or none take effect |
| Consistency | Preserve defined integrity rules |
| Isolation | Control interactions between concurrent transactions |
| Durability | Committed changes survive failures within durability guarantees |

Atomicity does not guarantee correct business logic.

Deducting two SIMs for a single reservation could be atomic
but still violate business consistency.

### Spring vs PostgreSQL

Spring manages transaction boundaries and resources.
PostgreSQL provides database transaction guarantees.

Conceptually, without Spring:

```java
connection.setAutoCommit(false);

try {
    deductInventory(connection);
    createReservation(connection);
    updateOrderStatus(connection);

    connection.commit();
} catch (Exception e) {
    connection.rollback();
    throw e;
}
```

Spring abstracts this infrastructure through @Transactional.

Participating operations use shared transactional resources,
including the associated database connection.

## 3. Spring Transaction Proxies

@Transactional is metadata, not executable transaction logic.

Spring provides transaction management through a proxy.

```text
Caller
  |
  v
Spring Proxy
  |-- Begin transaction
  |
  v
Target Service Method
  |
  v
Spring Proxy
  |-- Commit or rollback
  |
  v
Caller
```

### Self-Invocation Problem

```java
public void processOrder() {
    reserveInventory();
}

@Transactional
public void reserveInventory() {
    // Database operations
}
```

Calling processOrder() results in an internal call to
this.reserveInventory(), bypassing the Spring proxy.

Therefore, the inner annotation does not establish
a transactional boundary for that invocation.

An existing outer transaction can still remain active.

Solutions:

- Annotate the externally invoked service method.
- Move the transactional operation into another Spring bean.
- Use TransactionTemplate for programmatic transaction management.

Similar proxy limitations apply to @Async and @Cacheable.

### Thread-Bound Transactions

Spring's imperative transaction management binds resources
to the executing thread.

```text
Thread A → Transaction A → Connection A
Thread B → Transaction B → Connection B
```

A transaction does not automatically propagate to a newly
created thread or an ExecutorService worker.

Each worker calling a transactional Spring service can
establish its own transaction.

## 4. Transaction Propagation and Rollback

| Propagation | Behaviour |
|---|---|
| REQUIRED | Join existing transaction or create one |
| REQUIRES_NEW | Suspend existing transaction and start an independent one |
| MANDATORY | Require an existing transaction |

REQUIRED is the default.

Our implementation:

```text
OrderService.reserveInventory()
    BEGIN transaction
        |
        InventoryService.reserveInventory()
            Joins existing transaction
        |
        Update order
    COMMIT
```

Why not REQUIRES_NEW?

Inventory changes could commit independently even if
the outer order transaction subsequently fails.

MANDATORY is an alternative when an operation must
never execute independently of an existing transaction.

### Default Rollback Rules

| Exception | Default behaviour |
|---|---|
| RuntimeException | Rollback |
| Error | Rollback |
| Checked exception | Commit unless configured otherwise |

Override using:

```java
@Transactional(rollbackFor = Exception.class)
```

Catching an exception without propagating it may allow
the transaction to commit unless marked rollback-only.

### Java Failure vs Database Failure

Java-originated failure:
Spring intercepts the exception and requests rollback.

Database-originated failure:
PostgreSQL rejects the database operation or commit,
and the failure propagates through JDBC and Spring.

### Additional Transaction Settings

- isolation: Controls transaction isolation level.
- timeout: Limits transaction duration where supported.
- readOnly: An optimisation hint, not a universal write prohibition.

## 5. JPA Dirty Checking

Hibernate tracks changes to managed entities.

```java
SimInventoryEntity inventory =
        inventoryRepository.findBySimTypeForUpdate(simType)
                .orElseThrow();

inventory.reserveOne();
```

An explicit save() is unnecessary because the inventory
entity is managed within the active persistence context.

Hibernate detects the change and generates an UPDATE
during flushing.

This differs from our immutable SimOrder domain model,
which requires explicitly persisting its updated representation.

## 6. PostgreSQL Transaction Behaviour and MVCC

### Autocommit vs Explicit Transactions

Without an explicit transaction block, PostgreSQL normally
executes each statement within its own transaction.

```sql
BEGIN;

UPDATE sim_inventory
SET available_quantity = 99
WHERE sim_type = 'PHYSICAL';

ROLLBACK;
```

Explicit transactions allow multiple SQL statements
to succeed or fail together.

### Aborted Transaction State

When a SQL statement fails inside a PostgreSQL transaction,
the transaction generally enters an aborted state.

Subsequent statements fail until the transaction is rolled
back or recovered through an appropriate savepoint.

### MVCC

Multi-Version Concurrency Control allows transactions
to read appropriate row versions during concurrent updates.

Example:

```text
Initial inventory = 100

Transaction A updates inventory to 99 without committing.

Transaction A reads: 99
Transaction B reads: 100

Transaction A commits.

Transaction B's next READ COMMITTED query reads: 99
```

Ordinary SELECT queries can generally continue while
another transaction holds a row-level write lock.

### Isolation Anomalies

| Anomaly | Meaning |
|---|---|
| Dirty read | Read another transaction's uncommitted changes |
| Non-repeatable read | Same row returns different values |
| Phantom read | Repeated query returns a different matching row set |

### PostgreSQL Isolation Levels

| Level | Behaviour |
|---|---|
| READ UNCOMMITTED | Behaves like READ COMMITTED |
| READ COMMITTED | Each statement sees an appropriate committed snapshot |
| REPEATABLE READ | Stable transaction snapshot; prevents phantom reads |
| SERIALIZABLE | Successful transactions behave like serial execution |

PostgreSQL defaults to READ COMMITTED.

Spring Isolation.DEFAULT uses the database default.

REPEATABLE READ and SERIALIZABLE may produce serialization
failures requiring transaction retries.

Higher isolation does not eliminate every need for
application-level concurrency design.

## 7. Lost Updates

```text
Initial inventory = 100

Transaction A reads 100
Transaction B reads 100

A calculates 99
B calculates 99

A writes 99
B writes 99

Actual inventory:   99
Expected inventory: 98
```

One deduction is effectively lost.

Important distinction:

```sql
-- Write a previously calculated value
UPDATE sim_inventory
SET available_quantity = 99
WHERE sim_type = 'PHYSICAL';

-- Perform arithmetic inside the database
UPDATE sim_inventory
SET available_quantity = available_quantity - 1
WHERE sim_type = 'PHYSICAL';
```

Java-side decrement followed by a Hibernate UPDATE is
not necessarily equivalent to database-side arithmetic.

Under PostgreSQL READ COMMITTED, concurrent database-side
arithmetic updates can operate on the latest row version.

However, arithmetic alone does not prevent overselling.
An availability condition or other protection is required.

## 8. Concurrency Control Strategies

### Pessimistic Locking

Acquire a database lock before validating and modifying data.

```sql
SELECT *
FROM sim_inventory
WHERE sim_type = 'PHYSICAL'
FOR UPDATE;
```

Spring Data JPA:

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("""
        SELECT i FROM SimInventoryEntity i
        WHERE i.simType = :simType
        """)
Optional<SimInventoryEntity> findBySimTypeForUpdate(
        @Param("simType") String simType);
```

The competing transaction waits for the lock to be released.

The lock belongs to the database transaction,
not the Java object or repository.

- PESSIMISTIC_READ: Shared-style locking.
- PESSIMISTIC_WRITE: Exclusive-style locking.

Locks are normally released when the transaction ends.

### Optimistic Locking

```java
@Version
private Long version;
```

Conceptually:

```sql
UPDATE sim_inventory
SET available_quantity = 99,
    version = 6
WHERE sim_type = 'PHYSICAL'
AND version = 5;
```

If another transaction has already changed the version,
zero rows are updated and an optimistic locking failure occurs.

No upfront pessimistic lock is required, although the
database UPDATE still acquires appropriate write locks.

Retry, when appropriate, using a fresh transaction.

### Atomic Conditional Update

```sql
UPDATE sim_inventory
SET available_quantity = available_quantity - 1
WHERE sim_type = 'PHYSICAL'
AND available_quantity > 0;
```

Affected rows:

- 1: Reservation deduction successful.
- 0: No matching available inventory.

PostgreSQL READ COMMITTED re-evaluates the condition
against the updated row after waiting for a competing writer.

Spring Data JPA can implement this using @Modifying and JPQL.

Bulk updates bypass normal entity dirty checking and
may leave existing managed entities stale.

### Choosing a Strategy

| Strategy | Advantage | Trade-off |
|---|---|---|
| Pessimistic | Explicit protection before validation | Lock waiting and deadlocks |
| Optimistic | Suitable when conflicts are infrequent | Conflict handling and retries |
| Atomic update | Efficient for simple conditional counters | Less expressive for complex domain workflows |

Our choice: pessimistic locking because it provides explicit
concurrency protection while preserving domain-oriented validation.

The alternatives were studied but not implemented or benchmarked.

## 9. Order Locking vs Inventory Locking

Different locks protect different business invariants.

| Scenario | Protection |
|---|---|
| Two orders competing for the last SIM | Inventory lock |
| Same order attempting two reservations | Order lock |
| Reservation competing with rejection | Order lock |

### Reservation vs Rejection Race Condition

Without order locking:

```text
A reads order: CREATED
B reads order: CREATED

A validates reservation
B validates rejection

A deducts inventory and creates reservation
A commits INVENTORY_RESERVED

B saves REJECTED using previously validated state
```

Possible inconsistent result:

```text
Order status: REJECTED
Available inventory: 99
Reservation records: 1
```

Solution: acquire the order lock before validating
the lifecycle transition.

The second transaction then validates against the
latest committed order state.

All conflicting lifecycle operations follow this rule.

Ordinary GET requests do not require these write locks.

## 10. Idempotency and Defence in Depth

Scenario:

1. Reservation succeeds.
2. Client does not receive the response.
3. Client retries the reservation.

Inventory must not be deducted again.

Our protection layers:

```text
Order lock
    ↓
Domain state validation
    ↓
Inventory lock
    ↓
Database constraints
    ↓
Shared transaction boundary
```

The UNIQUE(order_id) constraint provides an additional
database-level defence against duplicate reservations.

If duplicate insertion fails after inventory deduction,
the shared transaction must roll back that deduction.

Idempotency concerns the intended effect of an operation,
not necessarily identical HTTP responses.

Our implementation prevents duplicate reservation effects,
but does not implement idempotency keys or replay the
original successful response.

## 11. Deadlocks

```text
Transaction A locks PHYSICAL
Transaction B locks ESIM

A waits for ESIM
B waits for PHYSICAL

Circular dependency → Deadlock
```

PostgreSQL detects the deadlock and aborts one transaction.

SQLSTATE: 40P01

Lock contention is waiting.
Deadlock is circular waiting.

### Lock Upgrade Deadlock

Two transactions acquire shared locks on the same row.

Both subsequently request exclusive locks.

Each may wait for the other to release its shared lock,
creating a deadlock.

### Prevention and Recovery

- Acquire locks in a consistent order.
- Keep transactions short.
- Avoid remote calls while holding database locks.
- Retry appropriate transient failures using fresh transactions.
- Use bounded retries, backoff and jitter.

Our lock acquisition order:

```text
Order → Inventory
```

Consistent ordering reduces deadlock risk but does not
guarantee that every possible deadlock is eliminated.

Automatic retries are not implemented yet.

## 12. Connection Pool Sizing and Scalability

Thread pools and connection pools manage different resources.

```text
Request / Worker Threads
          ↓
    HikariCP Pool
          ↓
      PostgreSQL
```

200 requests simultaneously requiring database connections
with a pool size of 10:

- Up to 10 requests hold connections.
- Remaining requests may wait for a connection.

A transaction waiting for a database lock can continue
occupying its connection.

### Theoretical Throughput

Throughput ≈ connections / connection holding time in seconds

| Connections | Holding time | Ideal transactions/sec |
|---|---|---|
| 10 | 20 ms | 500 |
| 10 | 100 ms | 100 |
| 10 | 200 ms | 50 |

These are theoretical estimates, not measured benchmarks.

Actual throughput depends on database CPU, I/O, query
performance, contention and application behaviour.

Increasing pool size can eventually reduce throughput
by overloading the database.

### Horizontal Scaling

```text
4 application instances × 10 connections
= Up to 40 database connections
```

Connection limits must be considered across all instances,
not only within one application.

### HikariCP vs PgBouncer

| HikariCP | PgBouncer |
|---|---|
| Application-side JDBC connection pool | External PostgreSQL connection pooler |
| Reuses application connections | Can multiplex client connections onto fewer server connections |
| Normally one pool per DataSource | Can serve multiple application instances |

```text
Application A → HikariCP ──┐
Application B → HikariCP ──┼── PgBouncer → PostgreSQL
Application C → HikariCP ──┘
```

PgBouncer transaction pooling returns server connections
for reuse after transactions finish.

Session-specific database features require compatibility checks.

PgBouncer was studied but not implemented.

## 13. Java Concurrency — ExecutorService and Future

### ExecutorService

```java
ExecutorService executor =
        Executors.newFixedThreadPool(2);
```

Manages reusable worker threads.

The standard fixed thread pool uses an unbounded task queue.

| Interface | Method | Return value | Checked exceptions |
|---|---|---|---|
| Runnable | run() | void | Not declared |
| Callable<T> | call() | T | Supported |

### Future

```java
Future<Optional<OrderResponse>> attempt =
        executor.submit(
            () -> orderService.reserveInventory(orderId)
        );

Optional<OrderResponse> response =
        attempt.get(10, TimeUnit.SECONDS);
```

Future represents the eventual result of an asynchronous task,
not the worker thread itself.

- submit(): Schedules a task without waiting for completion.
- get(): Waits for completion if necessary.
- ExecutionException: Wraps an exception thrown by the task.
- getCause(): Retrieves the underlying exception.
- TimeoutException: Waiting limit exceeded; task is not cancelled.
- isDone(): True after success, failure or cancellation.
- cancel(true): Attempts cancellation and interruption.

Calling get() sequentially does not serialize tasks
that have already been submitted.

### Nested Generic Types

```java
Future<Optional<OrderResponse>>
```

Future: Has the asynchronous operation completed?

Optional: Did the completed operation return an order?

These represent two independent concerns.

## 14. CountDownLatch

A synchronization mechanism that allows threads to wait
until a counter reaches zero.

```java
CountDownLatch readyLatch = new CountDownLatch(2);
CountDownLatch startLatch = new CountDownLatch(1);
```

Our concurrent test coordination:

```text
Step 1: Test thread submits both workers.

Step 2: Worker A signals ready.
        readyLatch: 2 → 1
        Worker A waits at startLatch.

Step 3: Worker B signals ready.
        readyLatch: 1 → 0
        Worker B waits at startLatch.

Step 4: Test thread's readyLatch.await() completes.
        Test thread releases startLatch: 1 → 0

Step 5: Both workers can execute their operations.

Step 6: Test thread collects results using Future.get().
```

Worker execution order may vary.

### Important Methods

- countDown(): Decrements the count without blocking.
- await(): Blocks until the count reaches zero.
- Timed await(): Returns true if released before timeout.
- CountDownLatch is one-shot and cannot be reset.

```java
if (!startLatch.await(10, TimeUnit.SECONDS)) {
    throw new IllegalStateException("Start signal timed out");
}
```

Ten seconds is the maximum waiting duration,
not a mandatory delay.

Latches coordinate worker starts. They do not guarantee
simultaneous execution, commits or actual database contention.

## 15. ExecutorService Cleanup

| Method | Behaviour |
|---|---|
| shutdown() | Reject new tasks; allow submitted tasks to finish |
| shutdownNow() | Attempt to interrupt active tasks |
| awaitTermination() | Wait for executor termination |

Use finally to clean up even if a test fails.

```java
finally {
    startLatch.countDown();
    executor.shutdownNow();

    assertTrue(
        executor.awaitTermination(10, TimeUnit.SECONDS)
    );
}
```

Why verify termination?

An unfinished worker could continue modifying the database
while the next test resets its fixtures.

shutdownNow() does not guarantee immediate termination.
Interruption is cooperative.

## 16. Additional Java and Spring Concepts

### Upper-Bounded Wildcard

```java
Class<? extends Throwable> expectedException
```

Accepts class objects representing Throwable or its subclasses.

Example:

```java
InsufficientInventoryException.class
```

.class returns a class object, not an exception instance.

Useful for reusable exception verification:

```java
assertInstanceOf(
    expectedException,
    exception.getCause()
);
```

Kotlin comparison: Class<out Throwable>

### Boolean XOR

```java
assertTrue(firstSucceeded != secondSucceeded);
```

| First | Second | Exactly one succeeds |
|---|---|---|
| true | true | false |
| true | false | true |
| false | true | true |
| false | false | false |

Equivalent to the boolean XOR operator (^).

### Ternary Operator

```java
String winningOrderId =
        firstSucceeded ? firstOrderId : secondOrderId;
```

Kotlin equivalent:

```kotlin
val winningOrderId =
    if (firstSucceeded) firstOrderId else secondOrderId
```

### Spring Data Derived Queries

```java
Optional<InventoryReservationEntity> findByOrderId(
        String orderId);
```

Spring Data derives the query from the method name
and corresponding entity property.

Optional is appropriate when the result contains
at most one matching entity.

### JPQL vs SQL

| JPQL | SQL |
|---|---|
| Entity names | Database table names |
| Java property names | Database column names |
| Entity-oriented queries | Relational queries |

```java
@Query("""
        SELECT i FROM SimInventoryEntity i
        WHERE i.simType = :simType
        """)
```

The alias i must be declared.

A missing alias caused repository query validation to fail,
preventing Spring's application context from starting.

Mock-based tests passed because they did not initialise
the actual Spring Data repository.

### Mockito Constructor Injection

@InjectMocks attempts constructor injection using compatible
available mocks, rather than their declaration order.

It generally attempts the largest constructor first.

It does not recursively construct the entire Spring dependency
graph or provide transactional proxy behaviour.

Missing dependencies can result in null constructor arguments.

Explicit constructor injection is preferable when
automatic mock injection becomes ambiguous.

## 17. Transaction Rollback Integration Testing

A business validation failure before any database write
does not prove rollback works.

We deliberately force a database failure after the
reservation changes have been made.

### PostgreSQL Deferred Constraint Trigger

```sql
CREATE CONSTRAINT TRIGGER reservation_failure_trigger
AFTER INSERT ON inventory_reservations
DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW
EXECUTE FUNCTION fail_reservation_for_test();
```

The test trigger:

1. Checks that inventory has been deducted.
2. Checks that the order status has been updated.
3. Raises an intentional exception at commit.

```sql
RAISE EXCEPTION 'Forced reservation failure for test';
```

Default PostgreSQL SQLSTATE for RAISE EXCEPTION: P0001.

Why deferred instead of immediate?

An immediate trigger could fail before Hibernate has
flushed all pending entity changes.

The deferred trigger allows verification that the expected
database changes occurred before commit was rejected.

### Expected Final Database State

| Data | After rollback |
|---|---|
| Available inventory | 100 |
| Reservation records | 0 |
| Order status | CREATED |

The trigger exists only in the test database and is
removed during test cleanup.

Validate the intended failure using its SQLSTATE and
specific error message, rather than accepting any exception.

This test verifies the shared application transaction
boundary and database atomicity during commit failure.

It does not independently prove Spring's default rollback
behaviour for Java-originated runtime exceptions.

## 18. Concurrent Integration Testing

### Test Scenarios

| Scenario | Expected result |
|---|---|
| Insufficient inventory | No reservation or status change |
| Sequential duplicate reservation | No additional deduction |
| Two orders competing for one SIM | Exactly one succeeds |
| Same order reserved concurrently | Exactly one succeeds |
| Reservation competing with rejection | Exactly one valid transition succeeds |

### Two Orders, One Available SIM

Expected final state:

- Inventory: 0.
- Reservation records: 1.
- Winning order: INVENTORY_RESERVED.
- Losing order: CREATED.
- Expected failure: InsufficientInventoryException.

### Concurrent Duplicate Reservation

Expected final state:

- Inventory: 99.
- Reservation records: 1.
- Order: INVENTORY_RESERVED.
- Expected failure: InvalidOrderStateTransitionException.

### Reservation vs Rejection

Both execution orders are valid.

| Data | Reservation wins | Rejection wins |
|---|---|---|
| Order status | INVENTORY_RESERVED | REJECTED |
| Inventory | 99 | 100 |
| Reservations | 1 | 0 |

The losing operation must fail with
InvalidOrderStateTransitionException.

Tests should accept every valid outcome rather than
assume which worker executes first.

### Reusable Concurrency Test Infrastructure

Shared helper responsibilities:

- Create worker threads.
- Coordinate worker starts.
- Collect Future results.
- Validate expected exceptions.
- Terminate worker threads.
- Return operation outcomes.

Individual tests retain their business-specific assertions.

Unexpected exception types, missing responses and timeouts
must fail the test rather than count as valid business failures.

Limitation: coordinated starts increase the opportunity for
concurrent execution but do not guarantee actual lock contention
or cover every possible thread interleaving.

## 19. Additional Database Testing Lessons

### Fixture Cleanup

Delete dependent records before parent records.

```sql
DELETE FROM inventory_reservations;
DELETE FROM sim_orders;

UPDATE sim_inventory
SET available_quantity = 100
WHERE sim_type = 'PHYSICAL';

UPDATE sim_inventory
SET available_quantity = 50
WHERE sim_type = 'ESIM';
```

Reset inventory seed rows instead of deleting them because
Flyway does not rerun applied versioned migrations.

Concurrency fixtures must be committed before worker
threads attempt to access them.

### JdbcTemplate Additional Behaviour

- execute(): Useful for DDL such as creating test triggers.
- update(): Returns the number of affected rows.
- queryForMap(): Requires exactly one matching row.

queryForMap() fails if zero or multiple rows are returned.

Use it when verifying that exactly one reservation exists
and checking multiple column values.

### Test Documentation

Use a short block comment above complex test methods
to explain the scenario and expected business outcome.

Avoid comments that merely repeat individual code statements.

---

## Sprint 4 — Project Progress

Implemented:

- Inventory and reservation database models.
- Flyway migrations V2–V4.
- Transactional inventory reservation.
- Inventory and order-level pessimistic locking.
- Duplicate reservation protection.
- Insufficient inventory handling.
- Transaction rollback fault injection.
- Three concurrent integration test scenarios.
- Reusable concurrency test infrastructure.

Studied but not implemented:

- Optimistic locking.
- Atomic conditional inventory updates.
- Automatic transaction retries.
- PgBouncer.
- Idempotency keys and response replay.

Regression verification:

```text
Command: ./mvnw clean verify

Tests run: 28
Failures: 0
Errors: 0
Skipped: 0

BUILD SUCCESS
Date: 5 December 2026
```
