# syntax=docker/dockerfile:1
# Build multi-stage. O contexto é a RAIZ do repositório (monorepo Gradle):
#   docker build -f microservices/notificacoes-service/Dockerfile .
# O estágio "build" é idêntico nos 5 Dockerfiles: o BuildKit reaproveita o resultado
# e o Gradle compila todos os serviços uma única vez.

# ---------- Estágio 1: compilação (JDK completo + Gradle) ----------
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace
COPY gradlew settings.gradle build.gradle gradle.properties ./
COPY gradle gradle
COPY spring-cloud spring-cloud
COPY microservices microservices
# Cache do Gradle entre builds; memória limitada para caber em máquinas modestas
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew bootJar -x test --no-daemon --max-workers=2 -Dorg.gradle.jvmargs=-Xmx512m

# ---------- Estágio 2: execução (só o JRE + o .jar) ----------
# 21-jre-alpine: a imagem 17-jre-alpine não existe para ARM (Mac M1/M2/M3).
# O bytecode continua Java 17 (options.release = 17) e roda normalmente no Java 21.
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S multaja && adduser -S multaja -G multaja
USER multaja
WORKDIR /app
COPY --from=build /workspace/microservices/notificacoes-service/build/libs/notificacoes-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
