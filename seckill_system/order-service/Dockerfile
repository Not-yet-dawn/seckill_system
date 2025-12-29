# Dockerfile for order-service (基于 JDK 21)
FROM eclipse-temurin:21-jdk-alpine

# 设置工作目录
WORKDIR /app

# 创建config目录
RUN mkdir -p /app/config

# 复制jar文件和配置文件到容器中
COPY target/order-service-1.0.0.jar app.jar
COPY src/main/resources/application.yml /app/config/application.yml
COPY conf/application-docker.yml /app/config/application-docker.yml
COPY src/main/resources/lua /app/config/lua

# 暴露端口
EXPOSE 8081

# 设置时区
ENV TZ=Asia/Shanghai

# 启动应用
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]