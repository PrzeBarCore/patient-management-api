FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY pom.xml .
COPY order-monitoring-worker/pom.xml ./order-monitoring-worker/

WORKDIR /app/order-monitoring-worker

RUN mvn dependency:go-offline

COPY order-monitoring-worker/src ./src

RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=builder /app/order-monitoring-worker/target/order-monitoring-worker-0.0.1-SNAPSHOT.jar ./app.jar

EXPOSE 8082

ENTRYPOINT ["java", "-jar", "app.jar"]