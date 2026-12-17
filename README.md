# Player (Onda — Local Android Music Player)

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

## O que está implementado (V1 + V2 + V3 + Design Onda)

- **Design System Onda (Dark-Mode Material 3 Expressive)**:
  - Paleta noturna (`#0E1014`, `#181B22`, `#232834`, destaque `#7C9CFF`), barras do sistema escuras edge-to-edge e numerais tabulares (`tnum`).
  - Tela de permissão com brilho radial suave, squircle `96dp` e botão pill.
  - Biblioteca **"Músicas"** com pills sutis (*Todas · Pastas · Playlists*), capas `52dp`, card ativo com **equalizador animado de 3 barras** e **Mini-Player flutuante translúcido**.
  - **Player Completo** com gradiente ambiente extraído dinamicamente da capa atual, **barra de progresso ondulada animada (wavy slider)** e botão **Play/Pause squircle `72dp`**.
- **Permissões adaptativas (`minSdk = 29`, `targetSdk = 35`)**: `READ_MEDIA_AUDIO` + `POST_NOTIFICATIONS` no Android 13+, `READ_EXTERNAL_STORAGE` no Android 10–12, e `FOREGROUND_SERVICE_MEDIA_PLAYBACK` no Android 14+.
- **Biblioteca local**: consulta `MediaStore` em `Dispatchers.IO` filtrando `IS_MUSIC != 0` nas pastas `Music/` e `Download/`, com atualização automática via `ContentObserver` e gesto pull-to-refresh.
- **Busca em tempo real**: busca inline filtrando título/artista, pastas ou playlists instantaneamente, ignorando maiúsculas e acentos.
- **Navegação por pastas**: abas **Todas**, **Pastas** (`RELATIVE_PATH`) e **Playlists**, com fila dedicada ao contexto selecionado.
- **Playlists locais em JSON**: criação, exclusão, adição/remoção de faixas salvas em `filesDir/playlists.json` (sem banco de dados).
- **Capas sem travar a rolagem**: carregamento assíncrono com `ContentResolver.loadThumbnail()` e cache em memória `LruCache` (zero dependências externas de imagem).
- **Reprodução em segundo plano + Aleatório/Repetir**: `PlaybackService` (`MediaSessionService`) com `ExoPlayer`, Audio Focus, pausa ao desconectar fones (`setHandleAudioBecomingNoisy(true)`), **Shuffle** e **Repeat** (`Off` / `Todas` / `Uma`).
- **Timer de sono (Sleep Timer)**: rodando no `PlaybackService` (funciona com tela bloqueada), com contagem regressiva ao vivo e presets de 5 a 90 minutos.
- **Equalizador nativo (`android.media.audiofx.Equalizer`)**: presets do aparelho, controle manual por banda em dB e persistência das preferências.
- **Lembrar onde parou**: persistência via `Preferences DataStore` salvando ID da faixa, posição em ms, modos de reprodução e equalizador.

## Roadmap — V4 (Playlists Automáticas / Smart Playlists 100% Offline)

Geração automática de playlists sem esforço manual e sem banco de dados pesado (usando metadados do `MediaStore` + estatísticas leves em JSON local):

- **Novas**: faixas adicionadas nos últimos **14 dias** (via `MediaStore.Audio.Media.DATE_ADDED`), saindo automaticamente após o prazo.
- **Mais escutadas**: ranking local contabilizando reproduções reais (faixas tocadas por pelo menos 30s ou 50% da duração), ignorando pulos rápidos.
- **Favoritas (❤️)**: curtir com 1 toque no Player Completo ou na lista, criando e atualizando a playlist automaticamente.
- **Mix do Dia (Daily Mix offline)**: mix automático de ~25 faixas que renova 1 vez por dia combinando favoritas/mais ouvidas (~60%), faixas novas (~20%) e pouco ouvidas (~20%).
- **Ouvidas recentemente**: histórico automático das últimas 25 faixas tocadas.
- **Esquecidas / Redescoberta**: faixas nunca ouvidas (`0` reproduções) ou não tocadas há mais de 30 dias.
- **Gêneros & Estilos automáticos**: detecção em 3 camadas — tag `GENRE` do `MediaStore` (ID3/Vorbis), nome da pasta (`RELATIVE_PATH`) e palavras-chave em título/artista/álbum (*Rock, Pop, Eletrônica, Hip-Hop/Trap, Lo-fi, Acústico, Ao Vivo, Remix, Phonk, MPB/Sertanejo*, etc.) — exibindo apenas estilos com pelo menos 3 faixas para manter a lista limpa.
- **Sets / Longas**: agrupa automaticamente áudios com mais de 6 minutos (sets, mixes, lives, podcasts locais).
