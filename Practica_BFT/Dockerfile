# Etapa 1: compila y empaqueta con Maven
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src/ ./src/
RUN mvn -q package

# Etapa 2: solo el JRE y el jar
FROM eclipse-temurin:21-jre
# Fuentes para que JFreeChart pueda dibujar texto en modo headless
RUN apt-get update && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /build/target/app.jar app.jar
ENTRYPOINT ["java", "-Djava.awt.headless=true", "-jar", "app.jar"]
CMD ["todo"]
