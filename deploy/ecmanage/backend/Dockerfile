# ecmanage 后端运行环境：Java 8。
# 构建前把 lx-boot/target/lingxiao.jar 放在本目录下（见 README）。
FROM eclipse-temurin:8-jre

ENV TZ=Asia/Shanghai \
    JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"

WORKDIR /app
COPY lingxiao.jar /app/lingxiao.jar

# 上传目录与日志目录由 docker-compose 挂载进来
RUN mkdir -p /app/data/upload /app/logs

EXPOSE 8080
ENTRYPOINT ["java", "-Xms256m", "-Xmx768m", "-XX:+UseG1GC", "-jar", "/app/lingxiao.jar", "--spring.profiles.active=prod"]
