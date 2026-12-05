FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build

WORKDIR /build
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl unzip \
    && rm -rf /var/lib/apt/lists/*

COPY mvnw pom.xml ./
COPY .mvn/ .mvn/
COPY gateway/pom.xml gateway/pom.xml
COPY src/servicio-identidad/pom.xml src/servicio-identidad/pom.xml
COPY src/servicio-laboratorios/pom.xml src/servicio-laboratorios/pom.xml
COPY src/servicio-reservas/pom.xml src/servicio-reservas/pom.xml
COPY src/servicio-laboratorios/src/ src/servicio-laboratorios/src/
RUN sh ./mvnw -B -ntp -pl src/servicio-laboratorios -am verify

FROM eclipse-temurin:25.0.5.1_2-jre-noble

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /build/src/servicio-laboratorios/target/servicio-laboratorios-0.0.1-SNAPSHOT.jar app.jar
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8081
USER 10001:10001
ENTRYPOINT ["java", "-jar", "app.jar"]
