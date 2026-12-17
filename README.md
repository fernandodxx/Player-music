# Player (Android Local Music Player — V1)

Player de música local 100% offline para Android em Kotlin, Jetpack Compose (Material 3) e AndroidX Media3, projetado para desenvolvimento e build 100% via CLI.

## Requisitos de Ambiente (CLI)

- **JDK 17** (ex.: `jdk17-openjdk` no Arch Linux)
- **Android SDK API 35** (`platforms;android-35`, `build-tools;35.0.0`, `platform-tools`)
- **Gradle** (apenas uma vez para gerar o `gradlew` e o `gradle-wrapper.jar`)
- **ADB** (`android-tools`) com depuração USB ativada no aparelho

### 1. Instalar JDK 17 e Gradle (Arch Linux)

```bash
sudo pacman -S jdk17-openjdk gradle android-tools
```

### 2. Configurar Android SDK API 35 (sem Android Studio)

Baixe o **Command line tools only (Linux)** no site oficial do Android Developers, extraia em `~/Android/Sdk/cmdline-tools/latest` e instale as plataformas:

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME=$HOME/Android/Sdk
export PATH=$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH

sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

### 3. Gerar o Gradle Wrapper (`./gradlew`)

Dentro de `/home/fernando/work/player`, execute uma única vez:

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk gradle wrapper --gradle-version 8.9
```

### 4. Compilar e instalar no celular via ADB

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME=$HOME/Android/Sdk

# Verificar aparelho conectado
adb devices

# Compilar e instalar versão debug
./gradlew installDebug

# Abrir o app direto pelo terminal
adb shell am start -n com.seuapp.player/.MainActivity

# Gerar APK release minificado com R8/ProGuard
./gradlew assembleRelease
```

## O que está implementado na V1

- **Permissões adaptativas (`minSdk = 29`, `targetSdk = 35`)**: `READ_MEDIA_AUDIO` + `POST_NOTIFICATIONS` no Android 13+, `READ_EXTERNAL_STORAGE` no Android 10–12, e `FOREGROUND_SERVICE_MEDIA_PLAYBACK` no Android 14+.
- **Biblioteca local**: consulta `MediaStore` em `Dispatchers.IO` filtrando `IS_MUSIC != 0` nas pastas `Music/` e `Download/`, com atualização automática via `ContentObserver` e gesto pull-to-refresh.
- **Capas sem travar a rolagem**: carregamento assíncrono com `ContentResolver.loadThumbnail()` e cache em memória `LruCache` (zero dependências externas de imagem).
- **Reprodução em segundo plano**: `PlaybackService` (`MediaSessionService`) com `ExoPlayer`, gerenciamento automático de Audio Focus e pausa ao desconectar fones (`setHandleAudioBecomingNoisy(true)`), sincronizado com notificação, tela de bloqueio e controles Bluetooth.
- **UI Material 3**: tela de permissão enxuta, biblioteca com contagem de faixas, Mini-Player fixo com barra fina de progresso e Player completo em `ModalBottomSheet` expansível.
