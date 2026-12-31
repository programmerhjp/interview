FROM eclipse-temurin:21-jre-jammy

WORKDIR /app
COPY target/followup-desk.jar /app/app.jar

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
