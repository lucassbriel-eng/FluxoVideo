# Rádio Voz 2 • Fire TV
[APK de teste](https://github.com/lucassbriel-eng/FluxoVideo/releases/download/radio-voz-2/Radio-Voz-2.apk) • [Versão anterior](https://github.com/lucassbriel-eng/FluxoVideo/releases/tag/radio-voz-450)

Aplicativo Android 8+ separado, construído pelo Gradle a partir de Java e Media3. Não substitui Rádio Voz 1 nem migra favoritos de outro pacote. Portal FM de Corinto é a favorita inicial. Para atualizar no futuro, a chave e o pacote têm de ser os mesmos. A assinatura atual é de teste.

Setas verticais escolhem a estação. OK sintoniza ou pausa. Segure OK para favoritar. Setas laterais mudam de categoria. Menu abre pesquisa, temporizador, rádios pessoais e diagnóstico. Para cadastrar uma das 100 rádios pessoais, use o endereço HTTPS direto da transmissão autorizada, sem login. Cada estação possui ID estável. O nome da faixa depende dos metadados emitidos pela rádio. Após erro o aplicativo tenta novamente com esperas de 2, 4, 8 e 16 s se ainda houver intenção de reproduzir. O protetor de tela escurece durante o uso e muda a posição do texto.

Os pedidos MEDIA_PLAY_FROM_SEARCH e SEARCH são aceitos por nome, apelido e frequência. A Alexa decide se encaminha o comando. Os testes do emulador verificam controles e seleção. A emissão ao vivo de cada estação, o áudio em segundo plano e a Alexa exigem validação no aparelho.

Build com JDK 17, Android SDK 35 e Gradle 8.9 usando gradle assembleDebug. Verificação local com javac -d tests Verify.java src/main/java/br/app/radiocel/Catalog.java e java -ea -cp tests br.app.radiocel.Verify.
