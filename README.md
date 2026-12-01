# Apiro SDK

## Modules

| Module | Purpose | Java |
|---|---|---|
| apiro-spec | Endpoint manifest model, no dependencies | 8 |
| apiro-spring-webmvc | Spring MVC detector, plain Spring, `@EnableApiro` | 8 |
| apiro-spring-boot-starter | Spring Boot auto-configuration, `apiro.enabled=true` | 8 |

Build: `mvn verify` (JDK 17 or later). CI runs the Spring modules against Boot 2.7 to 4.1 and Spring 5.3 to 7.0.

Licensed under the [Apache License 2.0](LICENSE).
