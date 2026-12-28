# ---- Build stage ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# Proxy support (generic; only active when a proxy is provided via HTTP(S)_PROXY build args).
# 1) Maven wrapper/Java honor the proxy through JAVA_TOOL_OPTIONS.
# 2) Maven dependency resolution honors it through ~/.m2/settings.xml.
RUN if [ -n "$HTTPS_PROXY" ]; then \
      hp="${HTTPS_PROXY#*://}"; h="${hp%%:*}"; p="${hp##*:}"; \
      mkdir -p /root/.m2; \
      printf '<settings><proxies><proxy><id>hp</id><active>true</active><protocol>http</protocol><host>%s</host><port>%s</port></proxy><proxy><id>hps</id><active>true</active><protocol>https</protocol><host>%s</host><port>%s</port></proxy></proxies></settings>' "$h" "$p" "$h" "$p" > /root/.m2/settings.xml; \
    fi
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
# LibreOffice (แปลงรายงาน .docx → .pdf) + ฟอนต์ไทย
#  - ใช้ proxy ของเครื่อง (ถ้ามี) ตอน apt-get
#  - คัดลอกฟอนต์จากโปรเจกต์: TH SarabunPSK (ฟอนต์ในเทมเพลตรายงาน) และ THSarabunNew (เอกสารอื่น)
RUN AP=""; if [ -n "$HTTP_PROXY" ]; then AP="-o Acquire::http::Proxy=$HTTP_PROXY -o Acquire::https::Proxy=$HTTPS_PROXY"; fi; \
    apt-get update $AP && \
    apt-get install -y --no-install-recommends libreoffice-writer fonts-thai-tlwg $AP && \
    rm -rf /var/lib/apt/lists/*
COPY fonts/THSarabunPsk /usr/share/fonts/truetype/cr/THSarabunPsk
COPY fonts/THSarabunNew /usr/share/fonts/truetype/cr/THSarabunNew
RUN fc-cache -f
EXPOSE 8080
# ให้ Cloud Run ($PORT) กำหนดพอร์ตได้ผ่าน SV_PORT
ENTRYPOINT ["sh","-c","java -jar app.jar --server.port=${SV_PORT:-8080}"]
