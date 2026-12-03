# syntax=docker/dockerfile:1

# ==========================================
# STAGE 1: BUILD — JAR faylni yaratish
# ==========================================

# Maven va Java 21 JDK mavjud build image
FROM maven:3.9-eclipse-temurin-21 AS builder

# Container ichidagi ishchi katalog
WORKDIR /build

# Maven konfiguratsiyasini nusxalash
COPY pom.xml .

# Dependency'larni oldindan yuklash va cache'da saqlash
# -B: interaktiv savollarsiz ishlash (Batch Mode)
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B dependency:go-offline

# Application source code'larini nusxalash
COPY src ./src

# Eski buildni tozalash va testlarni bajarmasdan JAR yaratish
# Maven cache orqali takroriy yuklashlarni kamaytirish
# Tayyor JAR faylni app.jar nomiga nusxalash
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B clean package -DskipTests && \
    cp target/*.jar app.jar


# ==========================================
# STAGE 2: RUNTIME — Application'ni ishlatish
# ==========================================

# Faqat Java 21 Runtime mavjud yengilroq image
FROM eclipse-temurin:21-jre AS runtime

# Application uchun ishchi katalog
WORKDIR /app

# Builder stage'dan faqat tayyor JAR faylni olish
# --chown: fayl egasining User ID va Group ID sini belgilash
COPY --from=builder --chown=10001:10001 \
    /build/app.jar /app/app.jar

# Xavfsizlik uchun application'ni root bo'lmagan userda ishlatish
USER 10001:10001

# Application foydalanadigan container portini ko'rsatish
EXPOSE 8080

# Container ishga tushganda Java application'ni boshlash
ENTRYPOINT ["java", "-jar", "/app/app.jar"]