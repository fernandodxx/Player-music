# Media3, Compose e AndroidX fornecem suas próprias regras consumer-proguard.
# Regras adicionais para garantir integridade do PlaybackService no R8.
-keep class com.seuapp.player.playback.PlaybackService { *; }
