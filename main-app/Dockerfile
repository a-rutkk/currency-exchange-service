FROM maven:3.9-eclipse-temurin-22 AS build
WORKDIR /app
COPY pom.xml .
COPY checkstyle.xml .
COPY pmd-ruleset.xml .
COPY main-app/pom.xml main-app/
COPY mock-service-1/pom.xml mock-service-1/
COPY mock-service-2/pom.xml mock-service-2/
RUN mvn dependency:go-offline -B -pl main-app
COPY main-app/src main-app/src
RUN mvn clean package -DskipTests -pl main-app

FROM eclipse-temurin:22-jre-alpine
WORKDIR /app
COPY --from=build /app/main-app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
