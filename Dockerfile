FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY gradlew gradle.properties ./
COPY gradle gradle
COPY docker/settings.gradle.kts docker/build.gradle.kts ./
COPY core core
COPY server server
RUN ./gradlew --no-daemon :server:installDist

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 pertinho && mkdir -p /data/photos && chown pertinho /data/photos
COPY --from=build /src/server/build/install/server /app
USER pertinho
ENV UPLOAD_DIR=/data/photos JAVA_OPTS="-Djava.awt.headless=true -XX:MaxRAMPercentage=70"
EXPOSE 8080
CMD ["/app/bin/server"]
