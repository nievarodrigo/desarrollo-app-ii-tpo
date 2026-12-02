# GOMARKET en un contenedor: misma app, mismo WildFly y misma configuración que scripts/levantar.sh.
#   docker compose up --build      → http://localhost:8080/ecommerce/

# --- Etapa 1: compilar el WAR con el wrapper de Maven ---
FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B -DskipTests package

# --- Etapa 2: WildFly 41 con la base H2 y el broker Artemis configurados ---
FROM quay.io/wildfly/wildfly:41.0.1.Final-jdk21
COPY scripts/datasource.cli scripts/mensajeria.cli scripts/seguridad.cli /tmp/cli/
RUN /opt/jboss/wildfly/bin/jboss-cli.sh --file=/tmp/cli/datasource.cli \
 && /opt/jboss/wildfly/bin/jboss-cli.sh --file=/tmp/cli/mensajeria.cli \
 && /opt/jboss/wildfly/bin/jboss-cli.sh --file=/tmp/cli/seguridad.cli \
 && rm -rf /opt/jboss/wildfly/standalone/configuration/standalone_xml_history
COPY --from=build /src/target/ecommerce.war /opt/jboss/wildfly/standalone/deployments/
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=12 \
  CMD curl -fs http://localhost:8080/ecommerce/api/v1/salud || exit 1
CMD ["/opt/jboss/wildfly/bin/standalone.sh", "-c", "standalone-full.xml", "-b", "0.0.0.0"]
