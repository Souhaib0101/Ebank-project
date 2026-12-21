FROM node:22-bookworm-slim AS web
WORKDIR /src
COPY angular-front/package*.json ./
RUN npm ci
COPY angular-front/ ./
RUN npm run build

FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN mvn -B -ntp -pl gateway -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=web /src/dist/angular-front/browser/ ./web/
COPY --from=build /src/gateway/target/gateway-0.0.1-SNAPSHOT.jar ./gateway.jar
USER 10001:10001
EXPOSE 9999
ENTRYPOINT ["java", "-jar", "gateway.jar"]
