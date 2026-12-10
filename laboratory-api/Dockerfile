FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY pom.xml .
COPY laboratory-api/pom.xml ./laboratory-api/

WORKDIR /app/laboratory-api

RUN mvn dependency:go-offline

COPY laboratory-api/src ./src

RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=builder /app/laboratory-api/target/laboratory-api-0.0.1-SNAPSHOT.jar ./app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]