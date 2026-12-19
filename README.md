# Galeria de Fotos 1.3

Galeria de fotos e vídeos em português para Android 8.0 ou superior. Esta versão adapta o projeto Android do FluxoVideo e usa o AndroidX Media3 para reproduzir e exportar vídeos no aparelho. O app funciona sem solicitar permissão de internet.

O pacote `br.com.galeriadefotos` tem uma assinatura nova e pode ser instalado ao lado da versão 1.2. Autorize o acesso às fotos e aos vídeos no primeiro uso. Os arquivos existentes continuam nas pastas originais. Os favoritos, os álbuns criados no app, as marcações de arquivo e as preferências ficam na instalação anterior.

## Primeiros passos

- Ao instalar pela primeira vez, toque em **Acessar fotos e vídeos** ou em **Escolher alguns arquivos**. Se autorizou somente as fotos, toque em **Autorizar vídeos**. O Android controla quais itens ficam disponíveis.
- Em **Galeria**, alterne entre **Tudo**, **Fotos** e **Vídeos**. A lupa pesquisa por nome, mês, ano, data ou álbum. O menu muda a ordem e o tamanho da grade. Para selecionar vários itens, segure uma miniatura ou toque no círculo ao lado de uma data.
- Em **Álbuns**, veja as pastas do aparelho ou toque em **+** para criar uma coleção. Adicione itens pelo **+** dentro de um álbum ou selecione-os na grade e toque em **Álbum**. As coleções guardam referências sem duplicar os arquivos.
- No visualizador, deslize para mudar de item e toque na imagem para ocultar ou mostrar os controles. O menu abre uma apresentação que mostra cada foto por quatro segundos e reproduz os vídeos até o fim.

## Vídeos

- Com o vídeo pausado ou em reprodução, afaste dois dedos para ampliar até 10×. Arraste com um dedo para mover a imagem. Toque duas vezes para ampliar a região escolhida em 2,5× ou voltar ao quadro inteiro. Para escolher um nível de zoom, toque na lupa ou no valor no alto da tela. Em 1×, o deslize horizontal volta a navegar entre fotos e vídeos.
- O **Print** e a impressão do quadro no visualizador usam a área visível. O zoom não modifica o arquivo. **Editar** e a apresentação de slides começam com o quadro inteiro.
- Toque em uma miniatura com duração para abrir o vídeo. Use a barra para ir ao trecho desejado e as setas para refinar a posição. Os passos usam a taxa de quadros informada pelo arquivo. O seletor **1×** muda somente a velocidade de reprodução.
- Para recortar um trecho, toque em **Editar**. Arraste as pontas da faixa de miniaturas ou toque na faixa e use os botões de marcar início e fim. O botão de reprodução mostra o intervalo selecionado. O alto-falante no editor permite remover o áudio da cópia.
- Use **Girar**, **Espelhar**, **Formato** para recorte central, **Filtros** ou **Ajustar** para brilho, contraste e saturação. A seta curva restaura a edição inicial.
- Toque em **Salvar cópia** e mantenha o aplicativo aberto até terminar. O vídeo editado vai para `Movies/Galeria de Fotos` em MP4. A compatibilidade com formatos, resolução e efeitos varia conforme os codecs e a GPU do aparelho. A exportação exige espaço livre para o arquivo temporário e a cópia.

## Fotos, prints e impressão

- Para ampliar uma foto, use dois dedos ou toque duas vezes. **Editar** oferece recorte livre, proporções predefinidas, rotação, espelhamento, brilho, contraste, saturação e filtros. Segure o ícone de olho para comparar e toque em **Salvar cópia** para exportar. As cópias usam a imagem decodificada, com até 3.200 pixels no lado maior ou menos conforme a memória disponível. Os metadados EXIF originais não são copiados.
- **Print** salva em PNG a área visível da foto ou do quadro atual do vídeo, sem as barras de controle. As capturas de vídeo usam a superfície de reprodução e limitam o lado maior a 3.840 ou 2.160 pixels conforme a memória disponível. As fotos da câmera, edições de imagem e capturas vão para `Pictures/Galeria de Fotos`.
- O ícone de impressora abre a impressão do Android para a foto ou o quadro atual, inclusive **Salvar como PDF** quando disponível. Na impressão em lote, cada página recebe uma foto ou o quadro inicial de um vídeo.
- No Android 8 e 9, salvar requer autorização de escrita.

## Lixeira e exclusão permanente

- Abra uma foto ou vídeo e toque em **⋯**. Para agir em vários arquivos, segure uma miniatura, marque os itens e toque em **Mais**.
- **Mover para a lixeira** permite restaurar os itens pelo Android. **Excluir permanentemente** apaga os arquivos do aparelho sem passar pela lixeira. Confira o nome ou a quantidade antes de confirmar. A exclusão permanente não pode ser desfeita.
- Para limpar a lixeira, abra **Galeria → ⋯ → Lixeira do Android** e toque em **Esvaziar lixeira**. O botão aparece fora da busca quando há itens. Dentro da lixeira, abra um item ou selecione vários para usar **Restaurar** ou **Excluir**.
- A lixeira exibe as fotos e os vídeos que o Android disponibiliza ao app a partir do Android 11. A exclusão direta também funciona em versões anteriores, conforme as permissões do aparelho. Arquivos abertos apenas para leitura pelo seletor ficam de fora. **Remover acesso da galeria** mantém o arquivo original.
- A exclusão permanente usa grupos de até 500 arquivos. O Android pode pedir uma confirmação por grupo ou, no Android 10, por arquivo. Se cancelar, os itens que já foram excluídos não serão recuperados. O app verifica os itens antes de enviar cada grupo e não adiciona automaticamente arquivos novos à seleção.

## Privacidade

Favoritos, álbuns personalizados e arquivo são marcações internas. Desinstalar ou limpar os dados do app remove essas marcações. **Arquivo** oculta itens somente na grade da galeria. **Lixeira do Android** funciona a partir do Android 11 para itens do MediaStore. O sistema controla confirmação, visibilidade, restauração e prazo de retenção.

A edição preserva os originais. A câmera, a seleção de documentos, a impressão e o compartilhamento usam serviços do Android ou aplicativos externos.

## Compilar

Use Android Studio ou JDK 17, Gradle 8.9, Android SDK 35 e Build Tools 35.0.0. Execute na raiz do projeto com `ANDROID_HOME` configurado.

```sh
gradle :app:assembleDebug :app:lintDebug
```

O pacote de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`. Para distribuir uma versão própria, use uma chave de assinatura particular e mantenha uma cópia segura fora do repositório. Atualizações sobre uma instalação existente precisam usar a mesma chave.

A rotina já existente do GitHub Actions gera o artefato de teste `FluxoVideo-debug`. O nome vem da configuração original do repositório. O APK desta branch instala a Galeria de Fotos. Uma compilação de teste do Actions usa uma assinatura diferente da compilação entregue diretamente.

Para verificar os cálculos de zoom, arraste e recorte com o JDK, execute estes comandos na raiz do projeto.

```sh
javac -encoding UTF-8 -d build/test app/src/main/java/br/com/galeriadefotos/VideoViewport.java tests/VideoViewportTest.java
java -cp build/test br.com.galeriadefotos.VideoViewportTest
```

## Verificação em aparelho

1. Teste acesso total, parcial e negado. Com acesso apenas às fotos, confira a opção de autorizar vídeos.
2. Alterne entre retrato, paisagem e uma janela estreita. Verifique a grade, as três opções de filtro, a busca e a seleção por dia.
3. Marque uma foto e um vídeo como favoritos, crie um álbum e confira a persistência ao reabrir.
4. Amplie uma foto, faça um print e compare o PNG ao enquadramento. Salve uma edição e confira o original.
5. Amplie o vídeo em reprodução. Pause, arraste, avance alguns quadros e faça um print. Confira o recorte do PNG e a prévia de impressão. Gire o aparelho e use o toque duplo para voltar a 1×.
6. Corte um trecho, retire o áudio, aplique um filtro e salve uma cópia. Confira duração, som e imagem no MP4, mantendo o original. Repita com cancelamento.
7. Selecione uma foto e um vídeo e salve como PDF. Confira as duas páginas e suas proporções.
8. Use uma biblioteca de teste com arquivos descartáveis. No Android 11 ou superior, mova uma foto e um vídeo para a lixeira, restaure um deles e exclua o outro de forma permanente.
9. Na galeria, cancele a exclusão direta no aviso do app e na confirmação do Android. Confirme que os arquivos seguem disponíveis. Repita confirmando a exclusão e confira que os itens não foram para a lixeira.
10. Na lixeira de teste, confirme que a busca não oferece **Esvaziar lixeira**. Saia da busca, esvazie a lixeira e confira que a biblioteca principal ficou intacta. Repita com mais de 500 arquivos, cancelando o segundo grupo.

Licença GPL-3.0 ou posterior, conforme o projeto de origem. Consulte [LICENSE](LICENSE).
