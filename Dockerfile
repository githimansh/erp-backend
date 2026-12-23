FROM maven:3-eclipse-temurin-25-noble AS build
WORKDIR /work
COPY pom.xml .
COPY main ./main
COPY test ./test
RUN mvn -B -ntp package -DskipTests

FROM eclipse-temurin:25-jre-noble
WORKDIR /app
COPY --from=build /work/target/Bilingsoftware-*.jar app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-XX:+UseSerialGC", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
