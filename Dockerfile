FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

LABEL authors="THAVISHA"

COPY pom.xml .
RUN mvn dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine AS production
RUN apk update && apk upgrade --no-cache
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=builder /app/target/*.jar /app/app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
