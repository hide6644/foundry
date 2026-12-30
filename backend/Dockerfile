# syntax=docker/dockerfile:1

FROM maven:3.9-eclipse-temurin-25 AS builder
WORKDIR /workspace

COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY config ./config
COPY src ./src
RUN mvn -B package -DskipTests \
    && rm -f target/*.original \
    && mv target/foundry-backend-*.jar target/app.jar \
    && java -Djarmode=tools -jar target/app.jar extract --destination target/extracted

FROM eclipse-temurin:25-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system foundry \
    && useradd --system --gid foundry foundry
WORKDIR /app

COPY --from=builder --chown=foundry:foundry /workspace/target/extracted/lib/ /app/lib/
COPY --from=builder --chown=foundry:foundry /workspace/target/extracted/app.jar /app/app.jar

USER foundry:foundry
EXPOSE 8080

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"

HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
    CMD curl -fsS http://127.0.0.1:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
