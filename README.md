# AsistenciaRutaApp - Proyecto Android + GitHub Actions APK Builder

## ¿Cómo funciona el flujo automático de Git para generar el `.apk`?

Este proyecto incluye el workflow `.github/workflows/build-apk.yml` configurado para:
1. Detectar cualquier push o archivo `.zip` subido a la rama principal (`main` o `master`).
2. Descomprimir automáticamente el `.zip` en la raíz del runner.
3. Configurar JDK 17, Android SDK (`cmdline-tools;latest`, `platforms;android-34`, `build-tools;34.0.0`) y Gradle Wrapper.
4. Compilar el proyecto y generar `app-debug.apk`.
5. Publicar el `.apk` tanto en la pestaña **Actions -> Artifacts** como en **Releases** de tu repositorio.
