FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /src
ARG MODULE
COPY . .
RUN mvn -B -ntp -pl "$MODULE" -am package -DskipTests \
    && cp "$MODULE"/target/*.jar /service.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /service.jar ./service.jar
USER 10001:10001
ENTRYPOINT ["java", "-jar", "service.jar"]
