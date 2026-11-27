# ---------- Tahap 1: build JAR dengan Maven ----------
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- Tahap 2: image runtime ringan ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/gbk-arena-experience-1.0.0.jar app.jar
ENV SPRING_PROFILES_ACTIVE=prod
# Batas memori untuk paket hosting kecil (±512 MB)
ENV JAVA_OPTS="-Xmx300m -Xss512k -XX:+UseSerialGC -XX:MaxMetaspaceSize=128m"
EXPOSE 8080
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
