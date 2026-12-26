# ---------- 1. Build du frontend React ----------
FROM node:22-alpine AS frontend
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
# --force : ignore @rolldown/binding-win32-x64-msvc (binaire Windows) sous Linux
RUN npm ci --force --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# ---------- 2. Build du backend (WAR) ----------
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package \
 && cp /root/.m2/repository/com/mysql/mysql-connector-j/*/mysql-connector-j-*.jar /app/mysql-connector-j.jar

# ---------- 3. Image finale WildFly ----------
FROM quay.io/wildfly/wildfly:latest-jdk21
ENV JBOSS_HOME=/opt/jboss/wildfly

# Driver MySQL (module WildFly) + datasource java:/MysqlDS
COPY --from=backend /app/mysql-connector-j.jar $JBOSS_HOME/modules/com/mysql/main/mysql-connector-j.jar
COPY docker/mysql-module.xml $JBOSS_HOME/modules/com/mysql/main/module.xml
COPY docker/configure.cli /tmp/configure.cli
RUN $JBOSS_HOME/bin/jboss-cli.sh --file=/tmp/configure.cli \
 && rm -rf $JBOSS_HOME/standalone/configuration/standalone_xml_history $JBOSS_HOME/standalone/data $JBOSS_HOME/standalone/log

# Backend : /mysterycity
COPY --from=backend /app/target/mysterycity.war $JBOSS_HOME/standalone/deployments/mysterycity.war
# Frontend : / (meme domaine que l'API -> pas de CORS, cookies et WebSocket OK)
COPY --from=frontend /app/dist $JBOSS_HOME/standalone/deployments/ROOT.war/
COPY docker/frontend-web.xml $JBOSS_HOME/standalone/deployments/ROOT.war/WEB-INF/web.xml
COPY docker/undertow-handlers.conf $JBOSS_HOME/standalone/deployments/ROOT.war/WEB-INF/undertow-handlers.conf
RUN touch $JBOSS_HOME/standalone/deployments/ROOT.war.dodeploy

COPY --chmod=755 docker/start.sh /opt/start.sh
EXPOSE 8080
CMD ["/opt/start.sh"]
