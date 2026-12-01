FROM eclipse-temurin:17-jre-alpine

WORKDIR /app
COPY target/*.jar /app/app.jar

EXPOSE 8081

HEALTHCHECK --interval=10s --timeout=3s --start-period=45s --retries=8 \
  CMD wget -qO- http://127.0.0.1:8081/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
