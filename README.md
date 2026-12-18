# Lume 1.1

Galeria de fotos e vídeos em português para Android 8.0 ou superior. A branch `galeria` adapta o projeto Android do FluxoVideo e usa o identificador `br.com.lume`, que permite instalar os dois aplicativos no mesmo celular. O Lume usa o AndroidX Media3 para reproduzir e exportar vídeos no aparelho. Não solicita permissão de internet.

## Primeiros passos

- Ao instalar pela primeira vez, toque em **Acessar fotos e vídeos** ou em **Escolher alguns arquivos**. Se você já autorizou as fotos na primeira versão, toque em **Autorizar vídeos**. O Android controla quais itens ficam disponíveis.
- Em **Galeria**, alterne entre **Tudo**, **Fotos** e **Vídeos**. A lupa pesquisa por nome, mês, ano, data ou álbum. O menu muda a ordem e o tamanho da grade. Para selecionar vários itens, segure uma miniatura ou toque no círculo ao lado de uma data.
- Em **Álbuns**, veja as pastas do aparelho ou toque em **+** para criar uma coleção. Adicione itens pelo **+** dentro de um álbum ou selecione-os na grade e toque em **Álbum**. As coleções guardam referências sem duplicar os arquivos.
- No visualizador, deslize para mudar de item e toque na imagem para ocultar ou mostrar os controles. O menu abre uma apresentação que mostra cada foto por quatro segundos e reproduz os vídeos até o fim.

## Vídeos

- Toque em uma miniatura com duração para abrir o vídeo. Use a barra para ir ao trecho desejado e as setas para refinar a posição. Os passos usam a taxa de quadros informada pelo arquivo. O seletor **1×** muda somente a velocidade de reprodução.
- Para recortar um trecho, toque em **Editar**. Arraste as pontas da faixa de miniaturas ou toque na faixa e use os botões de marcar início e fim. O botão de reprodução mostra o intervalo selecionado. O alto-falante no editor permite remover o áudio da cópia.
- Use **Girar**, **Espelhar**, **Formato** para recorte central, **Filtros** ou **Ajustar** para brilho, contraste e saturação. A seta curva restaura a edição inicial.
- Toque em **Salvar cópia** e mantenha o aplicativo aberto até terminar. O vídeo editado vai para `Movies/Lume` em MP4. A compatibilidade com formatos, resolução e efeitos varia conforme os codecs e a GPU do aparelho. A exportação exige espaço livre para o arquivo temporário e a cópia.

## Fotos, prints e impressão

- Para ampliar uma foto, use dois dedos ou toque duas vezes. **Editar** oferece recorte livre, proporções predefinidas, rotação, espelhamento, brilho, contraste, saturação e filtros. Segure o ícone de olho para comparar e toque em **Salvar cópia** para exportar. As cópias usam a imagem decodificada, com até 3.200 pixels no lado maior ou menos conforme a memória disponível. Os metadados EXIF originais não são copiados.
- **Print** salva em PNG o enquadramento visível da foto ou o quadro atual do vídeo, sem as barras de controle. As capturas de vídeo usam a superfície de reprodução e limitam o lado maior a 3.840 ou 2.160 pixels conforme a memória disponível. As fotos da câmera, edições de imagem e capturas vão para `Pictures/Lume`.
- O ícone de impressora abre a impressão do Android para a foto ou o quadro atual, inclusive **Salvar como PDF** quando disponível. Na impressão em lote, cada página recebe uma foto ou o quadro inicial de um vídeo.
- No Android 8 e 9, salvar requer autorização de escrita.

## Privacidade

Favoritos, álbuns personalizados e arquivo são marcações internas. Desinstalar ou limpar os dados do app remove essas marcações. **Arquivo** oculta itens somente na grade do Lume. **Lixeira do Android** funciona a partir do Android 11 para itens do MediaStore. O sistema controla confirmação, visibilidade, restauração e prazo de retenção.

A edição preserva os originais. A câmera, a seleção de documentos, a impressão e o compartilhamento usam serviços do Android ou aplicativos externos.

## Compilar

Use Android Studio ou JDK 17, Gradle 8.9, Android SDK 35 e Build Tools 35.0.0. Execute na raiz do projeto com `ANDROID_HOME` configurado.

```sh
gradle :app:assembleDebug :app:lintDebug
```

O pacote de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`. Para distribuir uma versão própria, use uma chave de assinatura particular e mantenha uma cópia segura fora do repositório. Atualizações sobre uma instalação existente precisam usar a mesma chave.

A rotina já existente do GitHub Actions gera o artefato de teste `FluxoVideo-debug`. O nome vem da configuração original do repositório. O APK desta branch instala o Lume. Uma compilação de teste do Actions usa uma assinatura diferente da compilação entregue diretamente.

## Verificação em aparelho

1. Teste acesso total, parcial e negado. Na atualização da versão 1.0, confira a opção de autorizar vídeos.
2. Alterne entre retrato, paisagem e uma janela estreita. Verifique a grade, as três opções de filtro, a busca e a seleção por dia.
3. Marque uma foto e um vídeo como favoritos, crie um álbum e confira a persistência ao reabrir.
4. Amplie uma foto, faça um print e compare o PNG ao enquadramento. Salve uma edição e confira o original.
5. Pause um vídeo, avance alguns quadros e faça um print. Confira o PNG e abra a prévia de impressão.
6. Corte um trecho, retire o áudio, aplique um filtro e salve uma cópia. Confira duração, som e imagem no MP4, mantendo o original. Repita com cancelamento.
7. Selecione uma foto e um vídeo e salve como PDF. Confira as duas páginas e suas proporções.
8. Com uma mídia descartável no Android 11 ou superior, teste cancelar a solicitação de lixeira, confirmar e restaurar.

Licença GPL-3.0 ou posterior, conforme o projeto de origem. Consulte [LICENSE](LICENSE).
