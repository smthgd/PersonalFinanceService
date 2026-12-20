FROM --platform=$BUILDPLATFORM maven:3.9.15-eclipse-temurin-26 AS build
WORKDIR /build
COPY pom.xml checkstyle.xml ./
COPY src/ src/
RUN mvn --batch-mode --no-transfer-progress verify

FROM eclipse-temurin:26-jre-noble AS runtime
WORKDIR /data
RUN chown 10001:10001 /data
COPY --from=build /build/target/PersonalFinanceService-*.jar /opt/app/application.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-cp", "/opt/app/application.jar", "org.example.Main"]
