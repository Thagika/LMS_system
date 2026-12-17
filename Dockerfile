FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

LABEL authors="THAVISHA"

COPY pom.xml .
RUN mvn dependency:go-offline

COPY src ./src

# --- TARGET: LOCAL DEVELOPMENT ---
FROM builder AS local
EXPOSE 8080
CMD ["mvn", "spring-boot:run", "-Dmaven.test.skip=true"]

# --- TARGET: PRODUCTION RELEASE ---
FROM eclipse-temurin:21-jre-alpine AS production

RUN apk update && apk upgrade --no-cache
WORKDIR /app

COPY target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
