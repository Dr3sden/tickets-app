
FROM eclipse-temurin:17-jdk-alpine AS build

WORKDIR /app

COPY pom.xml mvnw ./
COPY .mvn .mvn
COPY src src

RUN chmod +x mvnw && ./mvnw -B clean package

FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

RUN addgroup -S -g 10001 tickets && \
    adduser -S -D -H -u 10001 -G tickets tickets && \
    mkdir -p /app/efs && \
    chown -R tickets:tickets /app

COPY --from=build --chown=tickets:tickets /app/target/*.jar app.jar

USER tickets

EXPOSE 8080

ENTRYPOINT ["java", "-Xms64m", "-Xmx256m", "-jar", "app.jar"]
