# Fluxo Vídeo

Protótipo Android independente para descobrir e reproduzir vídeos públicos do YouTube. Interface e serviço de reprodução próprios; não modifica o APK oficial nem é fork de ReVanced ou NewPipe. Usa NewPipeExtractor para busca e resolução de mídia pública e AndroidX Media3 para reprodução e sessão de mídia em segundo plano. Não inclui SDK de anúncios. Não garante ausência de anúncios incorporados ao conteúdo.

## Estado
Versão experimental 0.1.0. A integração não oficial pode parar de funcionar e contrariar os termos do YouTube. Não implementa login, DRM, downloads, recomendações personalizadas, comentários, Shorts dedicados nem acesso a conteúdo privado ou pago. Respeite direitos e termos aplicáveis. Não afiliado ao YouTube ou NewPipe. A compilação e os testes em dispositivo ainda precisam ser verificados.

## Build
Android Studio, JDK 17, SDK 35 e Gradle 8.9. Abra a raiz e execute `gradle :app:assembleDebug`. Não inclui Gradle wrapper; use instalação local ou GitHub Actions. APK em `app/build/outputs/apk/debug/app-debug.apk`.

## APK pelo GitHub
Abra Actions → Build Android APK → execução bem-sucedida → Artifacts → FluxoVideo-debug. Extraia o APK do ZIP. Assinatura debug, não versão de distribuição.

## Testes manuais
- Busca e reprodução de vídeo público; sincronização de áudio/vídeo.
- Modo áudio, tela bloqueada, troca de app, controles na notificação e remoção dos fones.
- Falta de internet, links inválidos e restrições de vídeo.
- Persistência dos favoritos; Android 8 a 15, notificações e restrições de bateria.

## Privacidade e licença
Sem login, analytics, backend próprio ou chaves de API. Consultas e mídia vão aos serviços do YouTube; miniaturas são carregadas da rede. Favoritos permanecem no aparelho. GPL-3.0-or-later; veja LICENSE. Dependências mantêm suas licenças.
NewPipeExtractor: https://github.com/TeamNewPipe/NewPipeExtractor
Media3: https://developer.android.com/media/media3
Políticas YouTube: https://developers.google.com/youtube/terms/developer-policies
