FROM eclipse-temurin:21-jdk-alpine AS build

WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw ./

RUN chmod +x mvnw

COPY services/notification-service/pom.xml pom.xml
COPY services/notification-service/src/ src/

RUN ./mvnw -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -S notification \
    && adduser -S -G notification notification

COPY --from=build \
    /workspace/target/notification-service.jar \
    /app/notification-service.jar

USER notification

EXPOSE 8092

ENTRYPOINT ["java", "-jar", "/app/notification-service.jar"]