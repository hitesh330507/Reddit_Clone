FROM eclipse-temurin:25-jre-alpine

WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

ARG JAR_FILE=build/libs/post-service-0.0.1-SNAPSHOT.jar
COPY ${JAR_FILE} app.jar

RUN chown -R appuser:appgroup /app
USER appuser

EXPOSE 8083

ENTRYPOINT ["java", "-jar", "app.jar"]
