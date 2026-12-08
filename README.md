# FlowForge

[![Java 25](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot 4.1.1](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Maven 3.9.16](https://img.shields.io/badge/Maven-3.9.16-C71A36?logo=apachemaven&logoColor=white)](https://maven.apache.org/)
[![MySQL](https://img.shields.io/badge/Database-MySQL-4479A1?logo=mysql&logoColor=white)](https://www.mysql.com/)

FlowForge is a Java and Spring Boot web application for coordinating repository metadata, branches, pull requests, team membership, activity, and in-app notifications. It provides a browser-based workspace backed by Spring MVC, Thymeleaf, and JPA.

> **Scope note:** FlowForge currently stores repository and branch information in its own database. It does not clone or synchronize Git repositories, compare actual file contents, or perform GitHub operations. Pull-request merge checks are application-level rules and heuristics; marking a pull request merged changes its database status, not a Git branch.

## Contents

- [Purpose](#purpose)
- [Implemented features](#implemented-features)
- [Technology stack](#technology-stack)
- [Architecture](#architecture)
- [Project structure](#project-structure)
- [Data model](#data-model)
- [Authentication and roles](#authentication-and-roles)
- [Screenshots](#screenshots)
- [Prerequisites](#prerequisites)
- [Setup](#setup)
- [Configuration](#configuration)
- [Run the application](#run-the-application)
- [Testing](#testing)
- [Development workflow](#development-workflow)
- [Future improvements](#future-improvements)
- [Contributing](#contributing)

## Purpose

Teams need a shared place to track repository settings, branch policy, proposed changes, and review activity. FlowForge models these collaboration workflows in one web application, with repository-scoped roles and a dashboard for repositories, pull requests, notifications, and recent activity.

The current implementation is a workflow prototype rather than a Git hosting or Git integration service: repository URLs are saved as text, while branches and pull requests are records maintained by FlowForge.

## Implemented features

- User registration and login with BCrypt password hashing.
- Repository creation with an owner, URL, description, and default branch; the default branch is created as protected.
- Repository archive and unarchive actions.
- Repository member management for team leads, including assigning `CONTRIBUTOR` or `MAINTAINER` roles and removing members.
- Branch creation with a basic allowed-character check and duplicate-name prevention; the UI offers `ACTIVE` or `PROTECTED` status and a protection toggle. The `ARCHIVED` enum value exists, but there is no branch-archive workflow in the UI.
- Pull-request creation between two branches of the same repository, with persisted status and merge-check records.
- Application-level merge checks for branch/repository consistency, archived repositories, target-branch protection information, and a conflict-name/description marker heuristic.
- Pull-request approval, rejection, closure, and merge-state transitions, with repository permission checks.
- Dashboard summary counts, recent pull requests, recent activity, and per-user notifications.
- In-app notification read/unread tracking and activity logging.
- Thymeleaf pages styled by the shared stylesheet in [`src/main/resources/static/style.css`](src/main/resources/static/style.css).

**Important limitations:** Merge checks do not inspect commits or files. The conflict heuristic flags source branch names containing `conflict` or descriptions containing `[simulate-conflict]`; it is not a Git conflict detector. Branch protection and merge status are FlowForge records and do not enforce permissions in an external Git provider.

## Technology stack

| Component | Version / detail |
|---|---|
| Java | 25 (`<java.version>` in [`pom.xml`](pom.xml)) |
| Spring Boot | 4.1.1 (parent version in [`pom.xml`](pom.xml)) |
| Maven Wrapper | 3.9.16 (configured in [`.mvn/wrapper/maven-wrapper.properties`](.mvn/wrapper/maven-wrapper.properties)) |
| Web | Spring MVC via `spring-boot-starter-webmvc` |
| Views | Spring Boot Thymeleaf starter |
| Persistence | Spring Data JPA / Hibernate |
| Primary database | MySQL Connector/J at runtime; driver version is managed by Spring Boot |
| Demo/test database | H2 at runtime, configured for the `demo` profile and tests |
| Password hashing | Spring Security Crypto `BCryptPasswordEncoder` |
| Monitoring dependency | Spring Boot Actuator (no custom actuator endpoint configuration is present) |
| Tests | Spring Boot JPA, Thymeleaf, and Web MVC test starters; JUnit-based tests |

Dependency versions not explicitly set in `pom.xml` are managed by the Spring Boot parent.

## Architecture

FlowForge uses a conventional layered Spring application. `HomeController` handles browser routes and renders Thymeleaf templates; service classes implement workflow rules; Spring Data JPA repositories persist the entities.

```mermaid
flowchart LR
    Browser[Browser] --> MVC[Spring MVC controller<br/>HomeController]
    MVC --> Interceptor[AuthInterceptor<br/>HTTP session check]
    MVC --> Views[Thymeleaf templates<br/>HTML + style.css]
    MVC --> Services[Application services]
    Services --> Repos[Spring Data JPA repositories]
    Repos --> Entities[JPA entity model]
    Entities --> DB[(MySQL<br/>or H2 demo/test)]
    Services --> Logs[Activity and notification services]
    Logs --> Repos
```

The application is a server-rendered web app. Its controller routes are browser form/page routes, not a documented REST API.

## Project structure

```text
.
├── .mvn/wrapper/                 Maven Wrapper configuration
├── Dockerfile                    Multi-stage container build
├── mvnw, mvnw.cmd                Maven Wrapper launchers
├── pom.xml                       Maven dependencies and build configuration
├── render.yaml                   Render deployment configuration (demo profile)
└── src
    ├── main
    │   ├── java/com/flowforge/flowforge
    │   │   ├── FlowforgeApplication.java
    │   │   ├── HomeController.java
    │   │   ├── config/            Session interceptor, MVC, password encoder
    │   │   ├── exception/         User registration exception
    │   │   ├── model/             JPA entities and enums
    │   │   ├── repository/        Spring Data JPA interfaces
    │   │   └── service/           Business rules and workflow services
    │   └── resources
    │       ├── application.properties
    │       ├── application-demo.properties
    │       ├── static/style.css
    │       └── templates/         Thymeleaf pages
    └── test
        ├── java/com/flowforge/flowforge
        │   ├── config/
        │   ├── repository/
        │   ├── service/
        │   └── *Test.java
        └── resources/application.properties
```

## Data model

JPA entities define the persisted relationships below. `Notification.relatedEntityType` and `relatedEntityId` are descriptive metadata, not a foreign-key relationship. `ActivityLog.repo` is optional; the user login activity, for example, can be recorded without a repository.

```mermaid
erDiagram
    USER ||--o{ REPO : owns
    USER ||--o{ REPOSITORY_MEMBER : participates
    REPO ||--o{ REPOSITORY_MEMBER : has
    REPO ||--o{ BRANCH : contains
    USER ||--o{ BRANCH : creates
    REPO ||--o{ PULL_REQUEST : tracks
    BRANCH ||--o{ PULL_REQUEST : source_branch
    BRANCH ||--o{ PULL_REQUEST : target_branch
    USER ||--o{ PULL_REQUEST : authors
    PULL_REQUEST ||--o{ MERGE_CHECK : has
    USER ||--o{ ACTIVITY_LOG : performs
    REPO o|--o{ ACTIVITY_LOG : concerns
    USER ||--o{ NOTIFICATION : receives

    USER {
        Long id PK
        String username UK
        String email UK
        String passwordHash
        SystemRole role
        LocalDateTime createdAt
    }
    REPO {
        Long repoId PK
        String repoName
        String repoDescription
        String repoUrl
        String defaultBranch
        boolean archived
        Long owner_id FK
    }
    REPOSITORY_MEMBER {
        Long id PK
        Long user_id FK
        Long repo_id FK
        RepositoryRole role
    }
    BRANCH {
        Long branchId PK
        String branchName
        BranchStatus status
        Long repo_id FK
        Long created_by FK
    }
    PULL_REQUEST {
        Long pullRequestId PK
        String title
        String description
        Long repo_id FK
        Long source_branch_id FK
        Long target_branch_id FK
        Long created_by FK
        PullRequestStatus status
    }
    MERGE_CHECK {
        Long mergeCheckId PK
        Long pull_request_id FK
        CheckResult result
        String details
    }
    ACTIVITY_LOG {
        Long activityLogId PK
        Long user_id FK
        Long repo_id FK
        String action
        String details
    }
    NOTIFICATION {
        Long notificationId PK
        Long user_id FK
        String title
        String message
        boolean isRead
        String relatedEntityType
        Long relatedEntityId
    }
```

The database schema is generated/updated by JPA using `spring.jpa.hibernate.ddl-auto=update` in the default and demo profiles. Tests use an H2 in-memory database with `create-drop`.

## Authentication and roles

`AuthInterceptor` checks for a `User` stored in the HTTP session and redirects unauthenticated requests to `/login`. The landing page, login, registration, logout, static stylesheet, and error routes are public. Passwords are encoded and checked using Spring Security Crypto's BCrypt encoder.

This is custom session-based authentication, not Spring Security's web authentication/filter configuration. New registrations are always assigned the system role `DEVELOPER`; there is no registration option or in-app flow to promote a user to `TEAM_LEAD`.

| Role | Scope and implemented permissions |
|---|---|
| `TEAM_LEAD` (system role) | Can see all repositories, manage repository members, and acts as a manager for repository operations such as archive/unarchive, protected-branch changes, pull-request approval/rejection, and merge-state transitions. |
| `DEVELOPER` (system role) | Can see repositories they own or belong to. Can create repositories (the creator becomes its owner), create branches, and open pull requests in repositories where they are a member or owner. A developer who owns a repository or has the repository-level `MAINTAINER` role can perform manager-only repository and pull-request actions. |

Repository membership uses a separate role enum: `OWNER`, `MAINTAINER`, and `CONTRIBUTOR`. The repository creator is recorded as owner and added to its membership list with `OWNER`. Member administration through the service is restricted to system-role team leads; repository owners and maintainers have manager permissions for other repository actions. Members cannot remove or demote the owner.

## Screenshots

No screenshots are currently included in the repository.

## Prerequisites

- Java Development Kit (JDK) 25.
- MySQL for the default profile, or no external database when using the demo H2 profile.
- A shell: Bash on Linux or PowerShell on Windows.
- Network access on the first Maven Wrapper run to download Maven and dependencies.

The repository includes Maven Wrapper scripts, so a separate Maven installation is not required.

## Setup

### 1. Get the source

```bash
git clone https://github.com/Pop-eye-arch/FLOWFORGE.git
cd FLOWFORGE
```

On Windows PowerShell:

```powershell
git clone https://github.com/Pop-eye-arch/FLOWFORGE.git
Set-Location FLOWFORGE
```

### 2. Configure MySQL (default profile)

Create a MySQL database and a dedicated application user with privileges on that database. The default JDBC URL targets a local database named `my_project_db`; it includes `createDatabaseIfNotExist=true`, but the configured MySQL account still needs permission to create/use it. You can instead provide a URL for a database you created yourself.

Set the connection settings using environment variables as described in [Configuration](#configuration), then start the app. Do not commit credentials or put production credentials in source control.

For a local demo without MySQL, skip this step and use the `demo` profile.

## Configuration

The default settings are in [`src/main/resources/application.properties`](src/main/resources/application.properties); the H2 demo settings are in [`src/main/resources/application-demo.properties`](src/main/resources/application-demo.properties).

| Environment variable | Purpose | Default / behavior |
|---|---|---|
| `PORT` | HTTP port | `8080` |
| `SPRING_DATASOURCE_URL` | JDBC URL | Local MySQL URL for `my_project_db` |
| `SPRING_DATASOURCE_USERNAME` | Database user | Local-development fallback is defined in properties |
| `SPRING_DATASOURCE_PASSWORD` | Database password | Local-development fallback is defined in properties |
| `SPRING_PROFILES_ACTIVE` | Spring profile | Leave unset for the default MySQL profile; set to `demo` to use in-memory H2 |

The `demo` profile enables the H2 console at `/h2-console` and uses an in-memory database; its data is not durable across application restarts. The test profile similarly uses an isolated H2 database.

Example Linux/macOS shell configuration for MySQL (replace placeholders with your own local values):

```bash
export SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/my_project_db?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false'
export SPRING_DATASOURCE_USERNAME='your_local_database_user'
export SPRING_DATASOURCE_PASSWORD='your_local_database_password'
```

Example Windows PowerShell configuration:

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:mysql://localhost:3306/my_project_db?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false'
$env:SPRING_DATASOURCE_USERNAME = 'your_local_database_user'
$env:SPRING_DATASOURCE_PASSWORD = 'your_local_database_password'
```

For an H2 demo, set the profile instead:

```bash
SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

```powershell
$env:SPRING_PROFILES_ACTIVE = 'demo'
.\mvnw.cmd spring-boot:run
```

**Security recommendations:** the checked-in default properties include fallback values intended for local development. Override the datasource URL, username, and password in shared or deployed environments; use a least-privilege database account, TLS-enabled database connections where supported, and a secret manager or deployment environment variables. Do not expose the H2 console in a public deployment. The schema currently relies on Hibernate `update`; use an explicit migration strategy before production use.

## Run the application

With MySQL configured, start the application from the repository root:

```bash
./mvnw spring-boot:run
```

Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080). Register an account; new accounts have the `DEVELOPER` role. Team-lead setup is not currently exposed in the application UI.

To build and run the packaged application:

```bash
./mvnw clean package
java -jar target/FLOWFORGE-0.0.1-SNAPSHOT.jar
```

The repository also includes a [`Dockerfile`](Dockerfile) and [`render.yaml`](render.yaml). The Render configuration selects the `demo` profile, so it uses ephemeral in-memory H2 rather than durable MySQL storage.

### Browser routes

The application provides HTML views and form actions through `HomeController`:

| Method | Route | Purpose |
|---|---|---|
| `GET` | `/`, `/home` | Landing page |
| `GET`, `POST` | `/login` | Login form and submission |
| `GET`, `POST` | `/register` | Registration form and submission |
| `GET`, `POST` | `/logout` | End the session |
| `GET` | `/dashboard` | User dashboard |
| `GET` | `/repos` | Accessible repository list and member management |
| `POST` | `/repos/create` | Create repository |
| `POST` | `/repos/{id}/archive`, `/repos/{id}/unarchive` | Archive or unarchive repository |
| `POST` | `/repos/{id}/members/add` | Add a repository member |
| `POST` | `/repos/{id}/members/{memberId}/role` | Change a member's role |
| `POST` | `/repos/{id}/members/{memberId}/remove` | Remove a member |
| `GET` | `/branches` | Branch list, optionally filtered by `repoId` |
| `POST` | `/branches/create` | Create a branch |
| `POST` | `/branches/{id}/toggle-protect` | Toggle branch protection |
| `GET` | `/pulls` | Pull-request list and details |
| `POST` | `/pulls/create` | Open a pull request |
| `POST` | `/pulls/{id}/merge-checks` | Run or rerun application merge checks |
| `POST` | `/pulls/{id}/approve`, `/pulls/{id}/reject` | Review a pull request |
| `POST` | `/pulls/{id}/merge`, `/pulls/{id}/close` | Change pull-request state |
| `POST` | `/notifications/{id}/read`, `/notifications/read-all` | Mark notifications read |

## Testing

Run the full automated test suite:

```bash
./mvnw test
```

On Windows:

```powershell
.\mvnw.cmd test
```

The tests use the in-memory H2 test configuration. Coverage includes application context loading, MVC page and navigation flows, registration, password encoding, user and repository services, repository-member management, and JPA repository/entity persistence for users, repositories, members, branches, pull requests, merge checks, activity logs, and notifications.

To run one test class:

```bash
./mvnw -Dtest=RepoServiceTest test
```

## Development workflow

1. Create a feature branch from the default branch.
2. Keep changes focused and follow the existing package separation: controller, service, repository, model, and template/resource layers.
3. Add or update tests for behavior changes; use the H2 test profile for persistence and web-flow tests.
4. Run `./mvnw test` before submitting changes.
5. Open a pull request describing the change, how it was verified, and any configuration or migration impact.

## Future improvements

These are potential improvements, not features currently implemented:

- Integrate with Git hosting and Git repositories for actual branch, commit, file, and merge operations.
- Replace heuristic conflict checks with checks based on real repository contents.
- Add a secure administrative mechanism for granting or changing system roles.
- Add database migrations and a persistent database configuration for production deployments.
- Expand authorization, session-security, and production-profile configuration and testing.

## Contributing

Contributions should preserve the current architectural boundaries and avoid documenting behavior that is not implemented. Include focused tests for behavior changes, update relevant documentation, and describe any limitations or deployment changes in the pull request. Never commit passwords, tokens, or other secrets.
