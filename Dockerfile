# ---- Build stage ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -DskipTests dependency:go-offline || true
COPY src ./src
RUN ./mvnw -q -DskipTests package && cp target/*.jar app.jar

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
