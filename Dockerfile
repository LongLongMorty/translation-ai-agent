# syntax=docker/dockerfile:1

# =========================================================
# 阶段一：构建（Maven + JDK 21）
# =========================================================
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# 可选：通过构建参数指定 Maven 镜像（例如华为云 https://repo.huaweicloud.com/repository/maven/）
ARG MAVEN_MIRROR_URL=
COPY pom.xml ./
RUN mkdir -p /root/.m2 \
    && if [ -n "$MAVEN_MIRROR_URL" ]; then \
         printf '%s\n' "<settings><mirrors><mirror><id>custom-mirror</id><mirrorOf>central</mirrorOf><url>${MAVEN_MIRROR_URL}</url></mirror></mirrors></settings>" > /root/.m2/settings.xml; \
       fi \
    && mvn -B -q -DskipTests dependency:go-offline || true

COPY src ./src
RUN mvn -B -DskipTests package

# =========================================================
# 阶段二：运行（JRE 21，非 root 用户）
# =========================================================
FROM eclipse-temurin:21-jre

ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx768m"

WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd -r appuser && useradd -r -g appuser -d /app -s /usr/sbin/nologin appuser

COPY --from=build /workspace/target/translation-ai-agent-1.0.0.jar /app/app.jar
RUN mkdir -p /app/logs && chown -R appuser:appuser /app

USER appuser
EXPOSE 7002

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD curl -fsS http://127.0.0.1:7002/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java ${JAVA_OPTS} -jar /app/app.jar --spring.profiles.active=prod"]
