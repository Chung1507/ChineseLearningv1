FROM node:24-bookworm-slim AS frontend-build
WORKDIR /build/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend-build
WORKDIR /build/backend
COPY backend/pom.xml ./
COPY backend/src ./src
COPY --from=frontend-build /build/frontend/dist/ ./src/main/resources/static/
RUN mvn -B -DskipTests package && cp target/chineselearning-0.0.1-SNAPSHOT.jar /app.jar

FROM eclipse-temurin:21-jre-noble
WORKDIR /app
RUN apt-get update \
    && apt-get install -y --no-install-recommends espeak-ng \
    && espeak-ng --voices=cmn \
    && espeak-ng -v cmn -b 1 -w /tmp/mandarin.wav "你好" \
    && test -s /tmp/mandarin.wav \
    && rm /tmp/mandarin.wav \
    && rm -rf /var/lib/apt/lists/*
ENV APP_TTS_ESPEAK_EXECUTABLE=/usr/bin/espeak-ng
COPY --from=backend-build /app.jar ./app.jar
USER 10001:10001
EXPOSE 10000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
