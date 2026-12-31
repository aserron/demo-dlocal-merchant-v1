# Multi-stage build for Java 8 + Maven multi-module microservices
FROM maven:3.9-eclipse-temurin-8 AS builder
ARG MODULE
WORKDIR /workspace

COPY pom.xml ./
COPY merchant-app/pom.xml merchant-app/pom.xml
COPY payment-manager-app/pom.xml payment-manager-app/pom.xml
COPY simulator-app/pom.xml simulator-app/pom.xml
RUN mvn -B -pl ${MODULE} -am dependency:go-offline || true

COPY merchant-app/src merchant-app/src
COPY payment-manager-app/src payment-manager-app/src
COPY simulator-app/src simulator-app/src
RUN mvn -B -pl ${MODULE} -am package -DskipTests \
    && cp ${MODULE}/target/${MODULE}-*.jar /workspace/app.jar

FROM eclipse-temurin:8-jre
WORKDIR /app
COPY --from=builder /workspace/app.jar /app/app.jar

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
