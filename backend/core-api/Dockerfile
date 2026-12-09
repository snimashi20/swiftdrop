# ---- Stage 1: build the jar with Maven ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline || true
COPY src ./src
RUN mvn -q package -DskipTests

# ---- Stage 2: run it with a small Java image ----
FROM eclipse-temurin:21-jre
WORKDIR /app
# curl is what the container healthcheck runs. The base ships it today, but an image that
# dropped it would make core-api permanently unhealthy and block every dependent service,
# so install it explicitly rather than inherit it.
RUN apt-get update     && apt-get install -y --no-install-recommends curl     && rm -rf /var/lib/apt/lists/*
RUN groupadd --system swiftdrop && useradd --system --gid swiftdrop --no-create-home swiftdrop
RUN mkdir -p /app/uploads/proofs && chown -R swiftdrop:swiftdrop /app
COPY --from=build /app/target/*.jar app.jar
USER swiftdrop
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
