# Base image untuk build (sesuai toolchain Java 25 pada build.gradle)
FROM docker.io/library/eclipse-temurin:25-jdk AS build
WORKDIR /app

# Menyalin berkas Gradle terlebih dahulu agar layer dependensi ter-cache
COPY gradle ./gradle
COPY gradlew build.gradle settings.gradle ./

# Menghilangkan CRLF (aman dari Windows) dan set executable
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew

# Menyalin source code dan build bootJar
COPY src ./src
RUN ./gradlew --no-daemon bootJar -x test

# Base image runtime (lebih ringan, hanya JRE)
FROM docker.io/library/eclipse-temurin:25-jre
WORKDIR /app

# Menyalin bootJar dari build stage dengan ownership non-root
COPY --from=build --chown=10001:10001 /app/build/libs/kd1-be.jar ./app.jar

# Jalankan sebagai non-root user
USER 10001:10001

EXPOSE 8081

ENV SPRING_PROFILES_ACTIVE=prod
ENV TZ=Asia/Jakarta

ENTRYPOINT ["java", "-jar", "app.jar"]
