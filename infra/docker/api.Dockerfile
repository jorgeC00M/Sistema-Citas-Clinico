# El jar se compila antes, en CI: docker build -f infra/docker/api.Dockerfile backend
FROM eclipse-temurin:25-jre AS capas
WORKDIR /tmp
COPY target/citas.jar .
RUN java -Djarmode=tools -jar citas.jar extract --layers --destination app

FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --no-create-home citas
WORKDIR /app
COPY --from=capas /tmp/app/dependencies/ ./
COPY --from=capas /tmp/app/spring-boot-loader/ ./
COPY --from=capas /tmp/app/snapshot-dependencies/ ./
COPY --from=capas /tmp/app/application/ ./
USER citas
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=90s CMD ["bash", "-c", \
  "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /actuator/health/readiness HTTP/1.0\\r\\n\\r\\n' >&3 && head -1 <&3 | grep -q ' 200 '"]
ENTRYPOINT ["java", "-jar", "citas.jar"]
