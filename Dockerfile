FROM node:14-bullseye-slim AS web
WORKDIR /src
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ .
RUN npx react-scripts build

FROM maven:3.9-eclipse-temurin-11 AS build
WORKDIR /src
COPY pom.xml .scalafmt.conf ./
COPY src ./src
COPY --from=web /src/build ./src/main/resources/build
RUN mvn -q -B package

FROM eclipse-temurin:11-jre-jammy
WORKDIR /app
COPY --from=build /src/target/server.jar /src/target/web-crawler.jar ./
COPY data ./data
USER nobody
CMD ["sh", "-c", "exec java -XX:MaxRAMPercentage=70 -jar server.jar --serverInterface 0.0.0.0 --serverPort ${PORT:-8080}"]
