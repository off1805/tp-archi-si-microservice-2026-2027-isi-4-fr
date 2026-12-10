# syntax=docker/dockerfile:1.7
# ---------------------------------------------------------------------------
# notification-service — image construite depuis la racine du dépôt (POM parent requis) :
#   docker build -f notification-service/Dockerfile -t santeplus/notification-service .
# ---------------------------------------------------------------------------

# --- Étape 1 : compilation Maven (seul le module et ses dépendances) --------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
# Téléchargements Maven plus tolérants aux coupures réseau (réessais, connexions recyclées).
ENV MAVEN_OPTS="-Daether.transport.http.retryHandler.count=10 -Daether.transport.http.connectionMaxTtl=30 -Daether.connector.basic.threads=3"
COPY pom.xml ./
COPY eureka-server/pom.xml eureka-server/
COPY api-gateway/pom.xml api-gateway/
COPY patient-service/pom.xml patient-service/
COPY praticien-service/pom.xml praticien-service/
COPY rendezvous-service/pom.xml rendezvous-service/
COPY notification-service/pom.xml notification-service/
COPY composite-service/pom.xml composite-service/
COPY notification-service/src notification-service/src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -DskipTests -pl notification-service -am package \
 && cp notification-service/target/notification-service-*.jar /workspace/app.jar

# --- Étape 2 : exécution sur un JRE léger -----------------------------------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S santeplus && adduser -S santeplus -G santeplus \
 && mkdir -p /app/data && chown santeplus:santeplus /app/data
COPY --from=build /workspace/app.jar /app/app.jar
USER santeplus
EXPOSE 8084
ENV JAVA_OPTS="-Xms64m -Xmx256m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=12 \
  CMD wget -qO- http://localhost:8084/actuator/health | grep -q '"UP"' || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
