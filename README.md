# Rádio Voz 2.1

[Celular Android](https://github.com/lucassbriel-eng/FluxoVideo/releases/download/radio-voz-2.1/Radio-Voz-Mobile-2.1.apk) · [Fire TV](https://github.com/lucassbriel-eng/FluxoVideo/releases/download/radio-voz-2.1/Radio-Voz-TV-2.1.apk)

Abra pelo ícone para sintonizar automaticamente a Portal FM de Corinto, 100,5 MHz. Pedidos de outra estação via pesquisa têm prioridade. Voltar à tela pela notificação ou girar o celular mantém a sessão do player. A disponibilidade do áudio depende do sinal pela internet.

No celular, use os controles de toque, deslize as categorias e toque no coração ao lado da estação. Na TV, use as setas laterais para mudar de categoria, segure OK para favoritar e pressione OK para ouvir ou pausar. O menu das duas versões oferece busca, temporizador, diagnóstico e cadastro de até 100 rádios por link HTTPS. O player tenta reconectar em 2, 4, 8 e 16 segundos se ainda houver intenção de reproduzir.

Android 8 ou superior. Assinaturas temporárias e pacotes novos permitem manter os aplicativos anteriores. Favoritos e estações pessoais não são importados automaticamente. Desligue versões antigas que ainda estejam tocando.

Use Gradle 8.9, JDK 17 e Android SDK 35. Execute gradle assembleTvDebug assembleMobileDebug. O fluxo de teste usa o Android 11 sem rede para verificar o início da reprodução solicitada, a pausa e os controles. Valide o áudio e a Alexa no aparelho.
