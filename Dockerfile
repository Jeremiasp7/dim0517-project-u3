FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn clean package

FROM eclipse-temurin:17-jre

WORKDIR /app

ARG JAR_FILE=/app/target/loja-virtual-1.0.0.jar

COPY --from=build ${JAR_FILE} main.jar

EXPOSE 8080

ENTRYPOINT ["java","-jar","main.jar"]