# ============================================================================
# AI ShortLink Platform · 通用服务镜像（SRS 31.1「必须提供 Dockerfile」）
# 用法：docker build -f deploy/Dockerfile --build-arg SERVICE=link-service -t aislp/link-service:1.0.0 .
# SERVICE 取值：gateway | user-service | link-service | redirect-service | analytics-service | ai-service
# ============================================================================
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# 先只拷 POM，命中依赖层缓存
COPY pom.xml ./
COPY backend ./backend

RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -DskipTests package

FROM eclipse-temurin:21-jre

ARG SERVICE=user-service
ENV TZ=UTC \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    SPRING_PROFILES_ACTIVE=dev

WORKDIR /app
COPY --from=build /workspace/backend/${SERVICE}/target/*.jar /app/app.jar

# 业务服务不对外暴露端口，由 nginx / gateway 经内部网络访问
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
