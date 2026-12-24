# ---- Build stage ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# Maven wrapper/Maven run on the JVM, which ignores *_PROXY env vars.
# BuildKit injects HTTP_PROXY/HTTPS_PROXY/NO_PROXY into RUN steps (as build args),
# so translate HTTPS_PROXY into Java system properties via JAVA_TOOL_OPTIONS.
RUN hp="${HTTPS_PROXY#*://}"; if [ -n "$HTTPS_PROXY" ]; then export JAVA_TOOL_OPTIONS="-Dhttp.proxyHost=${hp%%:*} -Dhttp.proxyPort=${hp##*:} -Dhttps.proxyHost=${hp%%:*} -Dhttps.proxyPort=${hp##*:} -Dhttp.nonProxyHosts=localhost|127.0.0.1"; fi; chmod +x mvnw && ./mvnw -q -DskipTests dependency:go-offline || true
COPY src ./src
RUN hp="${HTTPS_PROXY#*://}"; if [ -n "$HTTPS_PROXY" ]; then export JAVA_TOOL_OPTIONS="-Dhttp.proxyHost=${hp%%:*} -Dhttp.proxyPort=${hp##*:} -Dhttps.proxyHost=${hp%%:*} -Dhttps.proxyPort=${hp##*:} -Dhttp.nonProxyHosts=localhost|127.0.0.1"; fi; ./mvnw -q -DskipTests package && cp target/*.jar app.jar

# ---- Runtime stage ----
FROM eclipse-temurin:25-jre
WORKDIR /app
ENV TZ=Asia/Bangkok
COPY --from=build /app/app.jar app.jar
# ไดเรกทอรีเก็บไฟล์อัปโหลด/ลายเซ็น (ผูก persistent disk หรือ GCS ในโปรดักชัน)
RUN mkdir -p /app/uploads
EXPOSE 8080
# ให้ Cloud Run ($PORT) กำหนดพอร์ตได้ผ่าน SV_PORT
ENTRYPOINT ["sh","-c","java -jar app.jar --server.port=${SV_PORT:-8080}"]
