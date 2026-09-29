# ==============================================================================
# Multi-stage Dockerfile for course-service
# Base image: Eclipse Temurin 21 (Java 21 LTS)
# Target container port: 8082
# ==============================================================================

# Stage 1: Build ứng dụng bằng Maven
FROM maven:3.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace

# Copy pom.xml và tải dependencies trước để tận dụng cache
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy toàn bộ mã nguồn và biên dịch
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Runtime image tối giản
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Cài đặt curl phục vụ health check trong container
RUN apk add --no-cache curl tzdata
ENV TZ=Asia/Ho_Chi_Minh

# Tạo non-root user vì an ninh
RUN addgroup -S lmsgroup && adduser -S lmsuser -G lmsgroup
USER lmsuser:lmsgroup

# Copy file jar từ builder stage
COPY --from=builder /workspace/target/*.jar app.jar

# Expose cổng dịch vụ 8082
EXPOSE 8082

# Cấu hình Healthcheck
HEALTHCHECK --interval=15s --timeout=5s --retries=3 \
  CMD curl -f http://localhost:8082/actuator/health || exit 1

# Kích hoạt Java 21 Virtual Threads & giới hạn RAM container
ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-Dspring.threads.virtual.enabled=true", \
  "-jar", "app.jar"]
