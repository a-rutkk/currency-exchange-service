# Currency Exchange Service

Educational Spring Boot microservice for managing currency exchange rates with external API integration, distributed caching, persistence, and comprehensive security.

## 📋 Table of Contents

- [Technologies](#technologies)
- [Features](#features)
- [API Endpoints](#api-endpoints)
- [Quick Start](#quick-start)
- [Architecture](#architecture)
- [Testing & Quality](#testing--quality)
- [Configuration](#configuration)
- [Database Schema](#database-schema)

## 🛠 Technologies

### Core Stack
- **Java 22** - Modern version with latest language features
- **Spring Boot 3.3.5** - Framework for production-ready applications
- **Spring Data JPA** - Data access layer with Hibernate
- **Spring Security** - Authentication and authorization
- **PostgreSQL 16** - Relational database for persistent storage
- **Redis 7** - In-memory cache for exchange rates
- **Liquibase** - Database migration management (YAML format)

### Resilience & Integration
- **Resilience4j 2.2.0** - Retry mechanism and circuit breaker pattern
- **REST Template** - External API communication
- **Scheduled Tasks** - Automatic rate updates

### Development & Testing
- **JUnit 5** - Unit and integration testing
- **Testcontainers 1.20.4** - Integration testing with real databases
- **Wiremock 3.10.0** - Mock external HTTP services
- **JaCoCo 0.8.12** - Code coverage analysis (70% minimum)
- **CheckStyle 3.5.0** - Code style enforcement
- **PMD 3.25.0** - Static code analysis and bug detection
- **PiTest 1.17.3** - Mutation testing (60% score minimum)

### DevOps & Documentation
- **Docker & Docker Compose** - Containerization and orchestration
- **Swagger/OpenAPI 2.7.0** - Interactive API documentation
- **Maven** - Build automation and dependency management

## ✨ Features

### Core Functionality
- **Multi-Source Exchange Rates**: Aggregates data from 4 sources (Fixer.io, ExchangeRatesAPI.io, 2 internal mock services)
- **Smart Rate Calculation**: Averages rates with outlier filtering (excludes values ±10% from median)
- **High-Performance Caching**: Redis-based caching for sub-millisecond response times
- **Historical Data**: PostgreSQL storage for trend analysis and audit trails
- **Scheduled Updates**: Automatic rate refresh every hour + manual refresh on startup
- **Trend Analysis**: Calculate percentage changes over configurable periods (12H, 10D, 3M, 1Y)

### Security & Resilience
- **Role-Based Access Control (RBAC)**: Three user levels with method-level security
  - `USER` - Basic currency queries
  - `PREMIUM_USER` - Access to trend analysis
  - `ADMIN` - Full management capabilities
- **Retry Pattern**: 3 attempts with exponential backoff (1s → 2s → 4s)
- **Circuit Breaker**: Automatic failover after 50% failure rate
- **Basic Authentication**: Secure HTTP Basic Auth with BCrypt password hashing

### Observability & Quality
- **Interactive API Documentation**: Swagger UI with try-it-out functionality
- **Comprehensive Testing**: Unit, integration, and mutation tests
- **Code Quality Gates**: Automated style checks, static analysis, and coverage enforcement
- **Health Checks**: Docker health monitoring for all services

## 🔌 API Endpoints

### Authentication
| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| POST | `/api/v1/auth/login` | Public | Verify credentials and get user info |
| POST | `/api/v1/auth/logout` | Authenticated | Invalidate session and clear credentials |

### Currency Operations
| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| GET | `/api/v1/currencies` | Public | List all supported currencies |
| POST | `/api/v1/currencies?currency=USD` | ADMIN | Add new currency to the system |
| GET | `/api/v1/currencies/exchange-rates?amount=15&from=USD&to=EUR` | Public | Calculate exchange rate with amount |
| POST | `/api/v1/currencies/refresh` | ADMIN | Force immediate rate refresh from all sources |
| GET | `/api/v1/currencies/trends?from=USD&to=EUR&period=12H` | PREMIUM_USER, ADMIN | Analyze rate trends over time |

### API Documentation
- **Swagger UI**: http://localhost:8080/swagger-ui.html
- **OpenAPI Spec**: http://localhost:8080/api-docs

## 👥 Default Users

Pre-configured users for testing and demonstration:

| Username | Password | Roles | Description |
|----------|----------|-------|-------------|
| `user` | `user` | USER | Basic access to public endpoints |
| `premium` | `premium` | USER, PREMIUM_USER | Access to trend analysis features |
| `admin` | `admin` | ADMIN | Full administrative privileges |

> **Note**: All passwords are BCrypt-encoded in the database (`$2a$10$...`). Change these credentials in production environments.

## 🚀 Quick Start

### Prerequisites

- **Docker** 20.10+ & **Docker Compose** 2.0+
- **Maven** 3.9+
- **Java JDK** 22

### Option 1: Full Docker Deployment (Recommended)

```bash
# Clone and navigate to project
cd currency-exchange-service

# Build the project
mvn clean install

# Start all services (database, cache, mock services, and main app)
docker-compose up --build

# Access the application
# Main App: http://localhost:8080
# Swagger UI: http://localhost:8080/swagger-ui.html
# Mock Service 1: http://localhost:8081
# Mock Service 2: http://localhost:8082
```

### Option 2: Local Development

```bash
# Start infrastructure only (PostgreSQL, Redis, mock services)
docker-compose up postgres redis mock-service-1 mock-service-2

# In a new terminal, run the main application locally
cd main-app
mvn spring-boot:run

# Application will be available at http://localhost:8080
```

### Option 3: Run Individual Services

```bash
# Start PostgreSQL
docker-compose up postgres

# Start Redis
docker-compose up redis

# Start mock services
docker-compose up mock-service-1 mock-service-2

# Run main app with IDE or Maven
```

### Verify Installation

```bash
# Health check (requires authentication)
curl -u user:user http://localhost:8080/api/v1/currencies

# Get exchange rate
curl -u user:user "http://localhost:8080/api/v1/currencies/exchange-rates?from=USD&to=EUR&amount=100"

# Login
curl -X POST -u admin:admin http://localhost:8080/api/v1/auth/login
```

## 🏗 Architecture

### Project Structure

```
currency-exchange-service/
├── main-app/                           # Main Spring Boot application
│   ├── src/main/java/com.example.currencyexchange/
│   │   ├── client/                     # External API clients (Fixer, ExchangeRates, Mock1, Mock2)
│   │   │   └── impl/                   # Client implementations with Resilience4j
│   │   ├── config/                     # Spring configurations
│   │   │   ├── RedisConfig.java        # Redis template and serialization
│   │   │   ├── RestClientConfig.java   # RestTemplate with error handling
│   │   │   └── SwaggerConfig.java      # OpenAPI documentation setup
│   │   ├── controller/                 # REST API endpoints
│   │   │   ├── AuthController.java     # Authentication operations
│   │   │   └── CurrencyController.java # Currency and exchange rate management
│   │   ├── dto/                        # Data Transfer Objects
│   │   ├── exception/                  # Custom exceptions + global exception handler
│   │   ├── model/                      # JPA entities (Currency, ExchangeRate, User, Role)
│   │   ├── repository/                 # Spring Data JPA repositories
│   │   ├── scheduler/                  # Scheduled tasks for rate updates
│   │   ├── security/                   # Spring Security configuration
│   │   │   ├── CustomUserDetailsService.java
│   │   │   └── SecurityConfig.java     # Security rules and authentication
│   │   └── service/                    # Business logic layer
│   │       ├── CurrencyService.java    # Currency management
│   │       └── ExchangeRateService.java # Rate aggregation and caching
│   ├── src/main/resources/
│   │   ├── db/changelog/               # Liquibase YAML migrations
│   │   │   ├── db.changelog-master.yaml
│   │   │   ├── 001-create-currencies-table.yaml
│   │   │   ├── 002-create-exchange-rates-table.yaml
│   │   │   ├── 003-create-users-and-roles.yaml
│   │   │   └── 004-insert-initial-data.yaml
│   │   └── application.yml             # Application configuration
│   ├── src/test/java/                  # JUnit 5 + Testcontainers + Wiremock tests
│   └── Dockerfile                      # Multi-stage build for production
├── mock-service-1/                     # Mock exchange rate provider #1
│   ├── src/main/java/                  # Simple Spring Boot app returning mock rates
│   ├── src/main/resources/application.yml
│   └── Dockerfile
├── mock-service-2/                     # Mock exchange rate provider #2
│   ├── src/main/java/
│   ├── src/main/resources/application.yml
│   └── Dockerfile
├── checkstyle.xml                      # CheckStyle rules configuration
├── pmd-ruleset.xml                     # PMD static analysis rules
├── docker-compose.yml                  # Multi-service orchestration
├── pom.xml                             # Parent Maven configuration
├── CODE_QUALITY.md                     # Quality tools documentation
└── README.md                           # This file
```

### Component Interaction Flow

```
┌─────────────┐
│   Client    │
└──────┬──────┘
       │ HTTP Request (Basic Auth)
       ▼
┌────────────────────────────────────────┐
│     Spring Security Filter Chain       │
│  (Authentication + Authorization)      │
└──────┬────────────────────────────┬────┘
       │                             │
       ▼                             ▼
┌─────────────────┐         ┌───────────────────┐
│ AuthController  │         │ CurrencyController │
└─────────────────┘         └────────┬───────────┘
                                     │
                    ┌────────────────┼────────────────┐
                    ▼                ▼                ▼
          ┌─────────────────┐ ┌─────────────┐ ┌──────────────┐
          │ CurrencyService │ │ExchangeRate │ │   Scheduler  │
          │                 │ │   Service   │ │(Hourly Cron) │
          └────┬────────────┘ └──────┬──────┘ └──────┬───────┘
               │                     │                │
               │          ┌──────────┴────────────────┘
               │          │
               ▼          ▼
     ┌──────────────────────┐      ┌─────────────────────┐
     │   Redis Cache        │      │  External API       │
     │  (Exchange Rates)    │      │  Clients (x4)       │
     └──────────────────────┘      └─────┬───────────────┘
                                          │ Resilience4j
               ┌──────────────────────────┤ (Retry + Circuit Breaker)
               ▼                          ▼
     ┌──────────────────┐     ┌────────────────────────┐
     │   PostgreSQL     │     │  Fixer.io              │
     │  - currencies    │     │  ExchangeRatesAPI.io   │
     │  - exchange_rates│     │  Mock Service 1        │
     │  - users, roles  │     │  Mock Service 2        │
     └──────────────────┘     └────────────────────────┘
```

### Key Design Patterns

- **Repository Pattern**: Data access abstraction via Spring Data JPA
- **Service Layer Pattern**: Business logic separation from controllers
- **Circuit Breaker Pattern**: Fail-fast for unreliable external services
- **Retry Pattern**: Transient failure handling with exponential backoff
- **Cache-Aside Pattern**: Redis caching with manual invalidation
- **Strategy Pattern**: Multiple exchange rate providers with fallback
- **Builder Pattern**: DTO construction (Lombok @Builder)

## 🧪 Testing & Quality

### Test Pyramid

#### Unit Tests
- **Framework**: JUnit 5 + Mockito
- **Coverage**: Services, controllers, utilities
- **Execution**: `mvn test`

#### Integration Tests
- **Framework**: Spring Boot Test + Testcontainers
- **Coverage**: 
  - Database layer (PostgreSQL container)
  - REST endpoints (MockMvc)
  - External clients (Wiremock)
- **Execution**: `mvn verify`

#### Mutation Tests
- **Framework**: PiTest 1.15.3
- **Purpose**: Validate test quality by introducing code mutations
- **Threshold**: 60% mutation score minimum
- **Execution**: `mvn org.pitest:pitest-maven:mutationCoverage`
- **Report**: `target/pit-reports/index.html`

### Code Quality Tools

> 📖 **Detailed documentation**: See [CODE_QUALITY.md](CODE_QUALITY.md)

#### JaCoCo - Coverage Analysis
```bash
# Run tests with coverage
mvn test jacoco:report

# Check thresholds (70% line, 60% branch)
mvn jacoco:check

# View report
open target/site/jacoco/index.html
```

#### CheckStyle - Code Style
```bash
# Check compliance with Google Java Style
mvn checkstyle:check

# Generate report
mvn checkstyle:checkstyle

# View report
open target/site/checkstyle.html
```
**Rules**: 120 char lines, max 150 line methods, complexity ≤15

#### PMD - Static Analysis
```bash
# Run PMD checks
mvn pmd:check

# Run Copy-Paste Detector (CPD)
mvn pmd:cpd-check

# Generate reports
mvn pmd:pmd pmd:cpd

# View reports
open target/site/pmd.html
open target/site/cpd.html
```
**Features**: Bug detection, dead code identification, complexity analysis

#### All Quality Checks
```bash
# Run everything (tests + coverage + style + PMD)
mvn clean verify
```

### Quality Metrics

| Tool | Metric | Threshold | Purpose |
|------|--------|-----------|---------|
| JaCoCo | Line Coverage | 70% | Code coverage by tests |
| JaCoCo | Branch Coverage | 60% | Conditional logic coverage |
| PiTest | Mutation Score | 60% | Test effectiveness |
| CheckStyle | Violations | 0 | Code style compliance |
| PMD | Priority 1-3 Bugs | 0 | Code quality issues |
| CPD | Duplicate Blocks | Minimal | Code duplication detection |

## ⚙️ Configuration

### Environment Variables

Configure the application using environment variables (defaults provided for local development):

#### Database Configuration
```bash
DB_HOST=localhost           # PostgreSQL host
DB_PORT=5432               # PostgreSQL port
DB_NAME=currency_exchange  # Database name
DB_USER=postgres           # Database username
DB_PASSWORD=postgres       # Database password
```

#### Cache Configuration
```bash
REDIS_HOST=localhost       # Redis host
REDIS_PORT=6379            # Redis port
REDIS_PASSWORD=            # Redis password (empty for local dev)
```

#### External APIs
```bash
# Fixer.io (requires API key for production)
FIXER_API_URL=https://api.fixer.io/latest
FIXER_API_KEY=your_key_here

# ExchangeRatesAPI.io (free tier available)
EXCHANGE_RATES_API_URL=https://api.exchangeratesapi.io/latest

# Mock services (Docker internal networking)
MOCK1_URL=http://mock-service-1:8081/rates
MOCK2_URL=http://mock-service-2:8082/rates
```

#### Scheduler Configuration
```bash
# Cron expression for rate updates (default: every hour)
SCHEDULER_CRON=0 0 * * * *
```

### Application Profiles

The application uses Spring profiles for different environments:

```bash
# Development (default)
mvn spring-boot:run

# Production (with Docker)
docker-compose up
```

### Resilience4j Settings

Configured in [application.yml](main-app/src/main/resources/application.yml):

**Retry Policy**:
- Max attempts: 3
- Initial wait: 1 second
- Backoff multiplier: 2x (1s → 2s → 4s)

**Circuit Breaker**:
- Failure threshold: 50%
- Sliding window: 10 calls
- Wait duration (open state): 10 seconds
- Half-open calls: 3

### Docker Compose Services

| Service | Port | Image | Health Check |
|---------|------|-------|--------------|
| postgres | 5432 | postgres:16-alpine | `pg_isready` |
| redis | 6379 | redis:7-alpine | `redis-cli ping` |
| mock-service-1 | 8081 | Custom build | HTTP /rates |
| mock-service-2 | 8082 | Custom build | HTTP /rates |
| main-app | 8080 | Custom build | Spring Actuator |

## 📊 Database Schema

### Entity Relationship Diagram

```
┌─────────────────┐         ┌──────────────────┐
│   currencies    │         │  exchange_rates  │
├─────────────────┤         ├──────────────────┤
│ id (PK)         │◄───────┤ base_currency_id │
│ code (UNIQUE)   │         │ target_currency_id
└─────────────────┘         │ rate             │
                            │ timestamp        │
                            └──────────────────┘
                                      
┌─────────────────┐   ┌────────────┐   ┌──────────────┐
│     users       │   │ user_roles │   │    roles     │
├─────────────────┤   ├────────────┤   ├──────────────┤
│ id (PK)         │──◄│ user_id    │   │ id (PK)      │
│ username (UQ)   │   │ role_id    │──►│ name (UNIQUE)│
│ password        │   └────────────┘   └──────────────┘
│ enabled         │
└─────────────────┘
```

### Tables

#### `currencies`
Stores supported currency codes (ISO 4217).

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGSERIAL | PRIMARY KEY | Auto-increment ID |
| code | VARCHAR(3) | UNIQUE, NOT NULL | ISO currency code (USD, EUR, etc.) |

**Initial data**: USD, EUR, GBP, JPY, CHF, CAD, AUD, CNY, PLN

#### `exchange_rates`
Historical exchange rate records for trend analysis.

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGSERIAL | PRIMARY KEY | Auto-increment ID |
| base_currency_id | BIGINT | FOREIGN KEY → currencies(id) | Source currency |
| target_currency_id | BIGINT | FOREIGN KEY → currencies(id) | Target currency |
| rate | DECIMAL(20,8) | NOT NULL | Exchange rate value |
| timestamp | TIMESTAMP | NOT NULL | Rate fetched time |

**Indexes**: 
- `idx_base_target_timestamp` on (base_currency_id, target_currency_id, timestamp)

#### `users`
Application users for authentication.

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGSERIAL | PRIMARY KEY | Auto-increment ID |
| username | VARCHAR(50) | UNIQUE, NOT NULL | Login username |
| password | VARCHAR(100) | NOT NULL | BCrypt hashed password |
| enabled | BOOLEAN | NOT NULL | Account status |

#### `roles`
Authorization roles for RBAC.

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGSERIAL | PRIMARY KEY | Auto-increment ID |
| name | VARCHAR(50) | UNIQUE, NOT NULL | Role name (ROLE_USER, etc.) |

**Initial data**: ROLE_USER, ROLE_PREMIUM_USER, ROLE_ADMIN

#### `user_roles`
Many-to-many relationship between users and roles.

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| user_id | BIGINT | FOREIGN KEY → users(id) | User reference |
| role_id | BIGINT | FOREIGN KEY → roles(id) | Role reference |

**Composite Primary Key**: (user_id, role_id)

### Liquibase Migrations

Database versioning managed by Liquibase with YAML changesets:

1. **001-create-currencies-table.yaml** - Currency reference table
2. **002-create-exchange-rates-table.yaml** - Historical rates storage
3. **003-create-users-and-roles.yaml** - Security tables
4. **004-insert-initial-data.yaml** - Seed data (currencies, users, roles)

**Migration tracking**: `databasechangelog` table

## 📝 Usage Examples

### Get Available Currencies
```bash
curl -u user:user http://localhost:8080/api/v1/currencies
```

### Calculate Exchange Rate
```bash
# Convert 100 USD to EUR
curl -u user:user "http://localhost:8080/api/v1/currencies/exchange-rates?from=USD&to=EUR&amount=100"
```

### Analyze Rate Trends (Premium Feature)
```bash
# Get 12-hour trend for USD/EUR
curl -u premium:premium "http://localhost:8080/api/v1/currencies/trends?from=USD&to=EUR&period=12H"

# Available periods: 12H, 10D, 3M, 1Y
```

### Admin Operations
```bash
# Add new currency
curl -X POST -u admin:admin "http://localhost:8080/api/v1/currencies?currency=SEK"

# Force rate refresh
curl -X POST -u admin:admin http://localhost:8080/api/v1/currencies/refresh
```

### Authentication
```bash
# Login and get user info
curl -X POST -u admin:admin http://localhost:8080/api/v1/auth/login

# Response:
# {
#   "username": "admin",
#   "roles": ["ROLE_ADMIN"],
#   "message": "Login successful"
# }
```

## 🚧 Troubleshooting

### Common Issues

**Issue**: Port 8080 already in use
```bash
# Find and kill process using port 8080 (Windows)
netstat -ano | findstr :8080
taskkill /PID <PID> /F
```

**Issue**: Database connection refused
```bash
# Check PostgreSQL is running
docker-compose ps postgres

# View logs
docker-compose logs postgres

# Restart service
docker-compose restart postgres
```

**Issue**: Redis connection timeout
```bash
# Verify Redis is accessible
docker exec -it currency-exchange-redis redis-cli ping
# Expected: PONG
```

**Issue**: External API rate limits
- Configure `FIXER_API_KEY` for higher Fixer.io limits
- Mock services provide unlimited requests for development

## 📚 Additional Resources

- **Code Quality Guide**: [CODE_QUALITY.md](CODE_QUALITY.md)
- **Spring Boot Documentation**: https://spring.io/projects/spring-boot
- **Resilience4j Guide**: https://resilience4j.readme.io
- **Docker Compose**: https://docs.docker.com/compose/

## 📄 License

Educational project for learning purposes. Free to use and modify.

---

**Project Version**: 1.0.0-SNAPSHOT  
**Last Updated**: February 2026  
**Java Version**: 22  
**Spring Boot Version**: 3.3.5
