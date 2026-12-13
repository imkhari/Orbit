FROM eclipse-temurin:17-jdk AS build
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
RUN chmod +x mvnw && ./mvnw --batch-mode --no-transfer-progress -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build --chown=10001:10001 /build/target/orbit-backend-1.0.0-SNAPSHOT.jar /app/orbit.jar
ENV SPRING_PROFILES_ACTIVE=production
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70.0"
USER 10001:10001
EXPOSE 8080
CMD ["sh", "-c", "exec java -jar /app/orbit.jar --server.address=0.0.0.0 --server.port=\"${PORT:-8080}\""]
