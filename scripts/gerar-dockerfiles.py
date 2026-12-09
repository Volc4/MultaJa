"""Gera os 5 Dockerfiles a partir de um único modelo, para que o estágio de build
seja idêntico em todos (o BuildKit então compila o monorepo uma só vez).

Uso, a partir da raiz do repositório:  python3 scripts/gerar-dockerfiles.py
"""
from pathlib import Path

PROJETOS = [
    ("spring-cloud/eureka-server", "eureka-server", 8761),
    ("spring-cloud/gateway", "gateway", 8080),
    ("microservices/usuarios-service", "usuarios-service", 8081),
    ("microservices/unidades-service", "unidades-service", 8082),
    ("microservices/notificacoes-service", "notificacoes-service", 8083),
]

MODELO = """# syntax=docker/dockerfile:1
# Build multi-stage. O contexto é a RAIZ do repositório (monorepo Gradle):
#   docker build -f {pasta}/Dockerfile .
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
RUN --mount=type=cache,target=/root/.gradle \\
    ./gradlew bootJar -x test --no-daemon --max-workers=2 -Dorg.gradle.jvmargs=-Xmx512m

# ---------- Estágio 2: execução (só o JRE + o .jar) ----------
# 21-jre-alpine: a imagem 17-jre-alpine não existe para ARM (Mac M1/M2/M3).
# O bytecode continua Java 17 (options.release = 17) e roda normalmente no Java 21.
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S multaja && adduser -S multaja -G multaja
USER multaja
WORKDIR /app
COPY --from=build /workspace/{pasta}/build/libs/{jar}-0.0.1-SNAPSHOT.jar app.jar
EXPOSE {porta}
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
"""

for pasta, jar, porta in PROJETOS:
    destino = Path(pasta) / "Dockerfile"
    destino.write_text(MODELO.format(pasta=pasta, jar=jar, porta=porta), encoding="utf-8")
    print("gerado:", destino)
