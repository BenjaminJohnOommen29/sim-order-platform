## Local Development Setup

### Prerequisites

- Java 21
- Docker with Docker Compose
- Git

### 1. Configure environment variables

Create a local environment configuration from the provided template:

```bash
cp .env.example .env
```
The .env.example file serves as a version-controlled template documenting the required environment variables, 
allowing developers to configure their local environment without exposing actual credentials.


Update the database password in `.env`.

The `.env` file is excluded from version control because it
contains environment-specific configuration and credentials.

### 2. Create the database volume

```bash
docker volume create sim-order-postgres-data
```

The database volume is managed independently of Docker Compose
to protect persisted data from Compose-managed deletion.

### 3. Start PostgreSQL

```bash
docker compose up -d
```

### 4. Start the application

Load the environment variables into the current shell:

```bash
set -a
source .env
set +a

Command	Purpose
set -a	      Automatically export variables that are subsequently defined or modified
source .env   Execute the contents of .env in the current shell
set +a	      Disable automatic exporting
```

Start Spring Boot using the Maven wrapper:

```bash
./mvnw spring-boot:run
```

Alternatively, configure the database environment variables
in your IntelliJ run configuration and start the application.

The application is available at:

http://localhost:8080

### 5. Run automated tests

```bash
./mvnw clean test
```

Integration tests use Testcontainers to provision an isolated
PostgreSQL instance.

Docker must be running, but the development database and
its credentials are not required.

### 6. Stop the database

```bash
docker compose down
```

Database records are retained in the external named volume.

----------------------

To run the project from terminal:

./mvnw clean spring-boot:run