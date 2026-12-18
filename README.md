# Lume

Galeria de fotos em português para Android 8.0 ou superior. A branch `galeria` adapta o projeto Android do FluxoVideo e usa o identificador `br.com.lume`, que permite instalar os dois aplicativos no mesmo celular. Esta versão não solicita acesso à internet.

## Uso

- **Acessar minhas fotos** abre a autorização de mídia do Android. **Escolher algumas fotos** usa o seletor de documentos. Em aparelhos com acesso parcial, use **Gerenciar** para ajustar a seleção.
- Em **Fotos**, toque na lupa para pesquisar por nome, mês, ano, data ou álbum. O botão de ajustes muda a ordem e o tamanho da grade. Pressione uma miniatura para selecionar várias fotos ou use o círculo ao lado da data.
- Em **Álbuns**, veja as pastas do aparelho ou toque em **+** para criar uma coleção. Para adicionar fotos, toque em **+** dentro do álbum ou selecione-as na grade e toque em **Álbum**. As coleções guardam referências aos arquivos, sem duplicá-los.
- No visualizador, deslize para mudar de foto, use dois dedos ou toque duas vezes para ampliar. Um toque esconde os controles. O menu oferece uma apresentação de slides com intervalo de quatro segundos.
- **Print** salva em PNG o enquadramento da foto visível na tela, sem botões ou barras. O ícone de impressora abre a impressão do Android, inclusive **Salvar como PDF** quando disponível. Na seleção em lote, cada página recebe uma foto.
- **Editar** oferece recorte livre, proporções predefinidas, rotação, espelhamento, brilho, contraste, saturação e filtros. Segure o ícone de olho para comparar, use a seta para desfazer e toque em **Salvar cópia** para exportar. As cópias usam a imagem decodificada, com até 3.200 pixels no lado maior ou menos conforme a memória disponível. Metadados EXIF não são copiados.
- A câmera externa, os prints e as edições salvam em `Pictures/Lume`. No Android 8 e 9, salvar requer autorização de escrita.
- O menu permite escolher o tema claro, escuro ou do sistema. **Arquivo** oculta fotos da grade do Lume. **Lixeira do Android** funciona a partir do Android 11 para itens do MediaStore. O sistema controla confirmação, visibilidade, restauração e prazo de retenção.

## Privacidade

Favoritas, álbuns personalizados e arquivo são marcações internas. Desinstalar ou limpar os dados do app remove essas marcações. Arquivar uma foto não a oculta de outros aplicativos. Os arquivos originais permanecem nos locais de origem. O Android e aplicativos externos processam as ações de câmera, seleção, impressão e compartilhamento.

## Compilar

Use Android Studio ou JDK 17, Gradle 8.9, Android SDK 35 e Build Tools 35.0.0. Execute na raiz do projeto com `ANDROID_HOME` configurado.

```sh
gradle :app:assembleDebug :app:lintDebug
```

O pacote de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`. Para distribuir uma versão própria, use uma chave de assinatura particular e mantenha uma cópia segura fora do repositório. Atualizações sobre uma instalação existente precisam usar a mesma chave.

A rotina já existente do GitHub Actions gera o artefato de teste `FluxoVideo-debug`. O nome vem da configuração original do repositório. O APK desta branch instala o Lume. Uma compilação de teste do Actions usa uma assinatura diferente da compilação entregue diretamente.

## Verificação em aparelho

1. Teste acesso total, parcial e negado e reabra o app após mudar as permissões.
2. Alterne entre retrato, paisagem e uma janela estreita. Verifique grade, busca, álbuns e seleção por dia.
3. Marque uma favorita, crie um álbum, reinicie e confira a persistência.
4. Amplie uma foto, faça um print e compare o PNG ao enquadramento. Salve uma edição e confira que o original permaneceu intacto.
5. Selecione duas fotos e salve como PDF. Confira o número de páginas e as proporções.
6. Com uma imagem descartável no Android 11 ou superior, teste cancelar a solicitação de lixeira, confirmar e restaurar.

Licença GPL-3.0 ou posterior, conforme o projeto de origem. Consulte [LICENSE](LICENSE).
