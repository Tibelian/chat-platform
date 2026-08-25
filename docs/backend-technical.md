# Backend Technical Notes

## Stack

- **Java 21**
- **Spring Boot 3.x**
- **Maven**

## Current backend status

- `backend\pom.xml` exists but is currently empty.
- Main class: `com.tibelian.chat.ChatApplication`
- Current endpoint: `GET /health`

## Recommended dependencies

```xml
<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-validation</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-actuator</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-websocket</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-jpa</artifactId>
    </dependency>
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
        <scope>runtime</scope>
    </dependency>
    <dependency>
        <groupId>org.flywaydb</groupId>
        <artifactId>flyway-core</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-test</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>
```

## Optional dependencies

- `springdoc-openapi-starter-webmvc-ui`
- `spring-boot-starter-data-redis`
- `org.testcontainers:postgresql`

## Simple `pom.xml` version example

```xml
<properties>
    <java.version>21</java.version>
</properties>
```

## Simple API example

```java
@RestController
public class HealthController {

    @GetMapping("/health")
    public String health() {
        return "Chat Platform is running";
    }
}
```

## Simple package structure

```text
com.tibelian.chat
├── ChatApplication
├── api
├── application
├── domain
├── infrastructure
└── config
```
