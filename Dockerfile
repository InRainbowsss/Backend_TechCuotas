# Stage 1: Compilación con Maven y JDK 21
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

# Cachear dependencias primero
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copiar código fuente y compilar el JAR ejecutable
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Imagen final liviana solo con JRE 21
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

ENV TZ=America/Lima

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-Duser.timezone=America/Lima", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
