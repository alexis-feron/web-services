# --- Étape 1 : build du jar avec le wrapper Maven ---
FROM eclipse-temurin:27-jdk AS build
WORKDIR /app

# On copie d'abord le pom pour profiter du cache Docker des dépendances
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src src
RUN ./mvnw -B package -DskipTests

# --- Étape 2 : image d'exécution, plus légère (JRE seulement) ---
FROM eclipse-temurin:27-jre
WORKDIR /app
# Dossier de la base SQLite, monté en volume par docker-compose
RUN mkdir -p /app/data
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
