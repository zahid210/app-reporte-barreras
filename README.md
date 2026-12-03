# Reporte de Barreras (Android)

Aplicación Android (Kotlin + Jetpack Compose + CameraX + Supabase) para reportar barreras arquitectónicas con evidencia fotográfica, descripción escrita/por voz y geolocalización.

## Requisitos de entorno

- **JDK 17 o JDK 21** (Gradle 8.13 soporta hasta JDK 23; si tu sistema usa JDK 27 por defecto, define `JAVA_HOME=/usr/lib/jvm/java-21-openjdk`).
- **Android SDK 36** (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 23`).

## Configuración local

1. Copia `local.properties.example` a `local.properties` (ignorado por Git).
2. Configura `sdk.dir`, `SUPABASE_URL` y `SUPABASE_ANON_KEY`.

## Compilación y pruebas

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew testDebugUnitTest assembleDebug
```

## Nota de seguridad antes de producción

- Verifica que **Row Level Security (RLS)** esté habilitado en Supabase para la tabla `reportes` y el bucket `reportes`.
- Antes de publicar en Google Play, cambia `applicationId` de `com.example.reportebarreras` a un identificador propio y configura la firma de release.
