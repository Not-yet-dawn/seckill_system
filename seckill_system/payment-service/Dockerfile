# Dockerfile for payment-service (基于 JDK 21)
FROM eclipse-temurin:21-jdk-alpine

# 设置工作目录
WORKDIR /app

# 创建config目录
RUN mkdir -p /app/config

# 复制jar文件和配置文件到容器中
COPY target/payment-service-1.0.0.jar app.jar
COPY src/main/resources/application.yml /app/config/application.yml
COPY conf/application-docker.yml /app/config/application-docker.yml

# 暴露端口
EXPOSE 8084

# 设置时区
ENV TZ=Asia/Shanghai

# 启动应用 - 使用Docker profile启用Nacos
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -Dspring.profiles.active=docker -Dspring.config.location=file:/app/config/application-docker.yml,classpath:/ -jar app.jar"]