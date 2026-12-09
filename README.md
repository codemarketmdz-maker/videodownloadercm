# Video Downloader CodeMarket

Aplicación Android nativa, minimalista y en español. Esta primera versión reconoce enlaces de YouTube, Instagram, Facebook, TikTok y X, permite abrirlos en la aplicación/navegador correspondiente y descarga enlaces HTTP(S) directos a archivos multimedia compatibles.

## Alcance y uso responsable

- La descarga integrada admite URL directas cuyo path termine en `.mp4`, `.webm`, `.mp3`, `.m4a` o `.mov`.
- Los enlaces a publicaciones de redes sociales no son archivos directos. La app los identifica y permite abrir la plataforma para usar sus funciones oficiales cuando estén disponibles.
- No extrae streams privados, no elude DRM, autenticación, paywalls ni controles de acceso.
- El usuario es responsable de contar con los derechos y permisos necesarios para descargar y conservar cada archivo.
- No se incluye extracción/conversión de audio ni integración con APIs privadas de redes sociales.

## Requisitos

- Android Studio reciente (opcional, para desarrollo local).
- JDK 17.
- Gradle 8.11.1.
- Android SDK Platform 35.

## Compilar localmente

Desde la raíz del repositorio:

```bash
gradle --version
gradle assembleDebug
```

APK de depuración:

`app/build/outputs/apk/debug/app-debug.apk`

## Compilación automática en GitHub

1. Creá un repositorio en GitHub, por ejemplo `VideoDownloaderCodeMarket`.
2. Subí todos los archivos de este proyecto a la rama `main`.
3. Entrá en **Actions** y habilitá GitHub Actions si GitHub lo solicita.
4. El workflow `.github/workflows/android.yml` compila el APK de depuración y un Android App Bundle (AAB) de lanzamiento en cada push, pull request o ejecución manual.
5. Abrí la ejecución finalizada y descargá el artefacto `Video-Downloader-CodeMarket-build`.
6. Descomprimí el artefacto y transferí `app-debug.apk` al Android para instalarlo. Puede ser necesario permitir la instalación desde esa fuente.

## Publicar en Google Play

El workflow también genera un AAB de lanzamiento, pero en esta plantilla queda sin firma. Para publicarlo en Google Play hay que configurar la firma con una clave de lanzamiento (keystore), protegerla mediante GitHub Secrets y firmar el AAB. No publiques el APK debug como versión de producción.

## Estructura

```text
VideoDownloaderCodeMarket/
├── .github/workflows/android.yml
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/codemarket/videodownloader/MainActivity.kt
│       └── res/values/styles.xml
├── build.gradle.kts
├── gradle.properties
└── settings.gradle.kts
```

## Próximas mejoras recomendadas

- Historial persistente consultando el estado de `DownloadManager`.
- Selector de calidad/formato solo cuando el origen autorizado ofrezca esas variantes.
- Compartir enlaces hacia la app mediante Android Sharesheet.
- Página de privacidad y política de uso antes de publicar.
- Firma segura del bundle de lanzamiento mediante GitHub Secrets.
