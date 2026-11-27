# AsistenciaRutaApp - Proyecto Android + GitHub Actions APK Builder

## ¿Cómo funciona el flujo automático de Git para generar el `.apk`?

Este proyecto incluye el workflow `.github/workflows/build-apk.yml` configurado para:
1. Detectar cualquier archivo `.zip` subido a la rama principal (`main` o `master`) —o también si subes el código directamente—.
2. Descomprimir automáticamente el `.zip` en la raíz del runner.
3. Configurar JDK 17, Android SDK y Gradle Wrapper.
4. Compilar el proyecto y generar `app-debug.apk`.
5. Publicar el `.apk` tanto en la pestaña **Actions -> Artifacts** como en **Releases** de tu repositorio.

## Configuración rápida en GitHub
1. Crea un repositorio en GitHub y sube este archivo ZIP (o su contenido) a la rama `main`.
2. (Opcional para tiempos de ruta en vivo) Ve a **Settings > Secrets and variables > Actions** en tu repositorio y agrega el secreto `MAPS_API_KEY` con tu clave de Google Cloud (Maps SDK for Android + Routes API).
3. En cuanto hagas push del `.zip` a `main`, entra a la pestaña **Actions** de GitHub y descarga tu `AsistenciaRuta-Debug-APK`.
