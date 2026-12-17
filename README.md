# Player (Android Local Music Player — V1)

Player de música local 100% offline para Android em Kotlin, Jetpack Compose (Material 3) e AndroidX Media3, projetado para desenvolvimento e build 100% via CLI.

## Ambiente configurado nesta máquina

- **JDK 17 (`temurin-17`)** gerenciado automaticamente pelo [mise.toml](mise.toml)
- **Android SDK API 35** em `~/Android/Sdk` (apontado em `local.properties`)
- **Gradle Wrapper (`./gradlew`)** na versão `8.9`

## Compilar e instalar no celular via ADB

```bash
cd /home/fernando/work/player

# (Na primeira vez neste diretório, caso o mise peça permissão)
mise trust

# Verificar celular conectado (com Depuração USB ativada)
adb devices

# Compilar e instalar versão debug no celular
./gradlew installDebug

# Abrir o app direto pelo terminal
adb shell am start -n com.seuapp.player/.MainActivity

# Gerar APK release minificado com R8/ProGuard (~3.2 MB)
./gradlew assembleRelease
```

## O que está implementado (V1 + V2 + V3)

- **Permissões adaptativas (`minSdk = 29`, `targetSdk = 35`)**: `READ_MEDIA_AUDIO` + `POST_NOTIFICATIONS` no Android 13+, `READ_EXTERNAL_STORAGE` no Android 10–12, e `FOREGROUND_SERVICE_MEDIA_PLAYBACK` no Android 14+.
- **Biblioteca local**: consulta `MediaStore` em `Dispatchers.IO` filtrando `IS_MUSIC != 0` nas pastas `Music/` e `Download/`, com atualização automática via `ContentObserver` e gesto pull-to-refresh.
- **Busca em tempo real**: lupa na barra superior filtrando título/artista, pastas ou playlists instantaneamente, ignorando maiúsculas e acentos.
- **Navegação por pastas**: abas **Todas**, **Pastas** (`RELATIVE_PATH`) e **Playlists**, com fila dedicada ao contexto selecionado.
- **Playlists locais em JSON**: criação, exclusão, adição/remoção de faixas salvas em `filesDir/playlists.json` (sem banco de dados).
- **Capas sem travar a rolagem**: carregamento assíncrono com `ContentResolver.loadThumbnail()` e cache em memória `LruCache` (zero dependências externas de imagem).
- **Reprodução em segundo plano + Aleatório/Repetir**: `PlaybackService` (`MediaSessionService`) com `ExoPlayer`, Audio Focus, pausa ao desconectar fones (`setHandleAudioBecomingNoisy(true)`), **Shuffle** e **Repeat** (`Off` / `Todas` / `Uma`).
- **Timer de sono (Sleep Timer)**: rodando no `PlaybackService` (funciona com tela bloqueada), com contagem regressiva ao vivo e presets de 5 a 90 minutos.
- **Equalizador nativo (`android.media.audiofx.Equalizer`)**: presets do aparelho, controle manual por banda em dB e persistência das preferências.
- **Lembrar onde parou**: persistência via `Preferences DataStore` salvando ID da faixa, posição em ms, modos de reprodução e equalizador.
- **UI Material 3**: tela de permissão enxuta, biblioteca com abas, Mini-Player fixo com barra fina de progresso e Player completo em `ModalBottomSheet` expansível.
