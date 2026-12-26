# Lume 1.1 beta • Android 10+
[APK de teste](https://github.com/lucassbriel-eng/FluxoVideo/releases/download/lume-v1.1-beta/Lume-1.1-beta.apk)

Instala em paralelo à 1.0, com dados separados. A assinatura desta beta é temporária. Não desinstale a versão anterior para testar. O pacote antigo fica na branch lume. Esta versão não usa o proxy HTTPS nem solicita certificado. Se instalou a CA de teste da versão antiga, remova apenas a CA Lume YouTube nas credenciais do usuário do Android após desativar o proxy.

## Proteção
Ative Proteção DNS e aceite a VPN local. Acompanhe o número de consultas. A VPN trata pacotes DNS UDP normais nos dois endereços virtuais IPv4 e IPv6. Não trata DNS por TCP, DNS criptografado de terceiros ou anúncios misturados ao conteúdo. Em caso de falha tenta reabrir a leitura até três vezes. O diagnóstico informa a rede, modo local e economia de bateria. Firewall por aplicativo, VPN remota e DNS são modos exclusivos. O firewall bloqueia a rede dos apps selecionados apenas enquanto estiver ativo. O Android gerencia o perfil IKEv2.

As contagens DNS por dia ficam locais, sem nomes de domínio. Atividade mostra hoje e as janelas móveis de 7 e 30 dias. Ajustes permite escolher um perfil, revisar o diagnóstico e salvar ou restaurar filtros e favoritos. O arquivo contém endereços em texto aberto. Guarde em local privado. Família oculta prateleiras de Shorts e restringe o TikTok. Não é controle parental inviolável.
## Uso
Abra o YouTube pelo cartão da tela inicial, inicie o vídeo e aguarde o controle de mídia aparecer antes de minimizar. Para encerrar o áudio use o botão de parar ou feche a página no menu. O botão de relógio programa uma pausa. A janela flutuante está no menu da página. A disponibilidade depende do Android, da versão do WebView, da página e das regras de economia de bateria. Alguns provedores de login restringem navegadores incorporados.

Em Proteção, os filtros de página e rede podem ser ajustados individualmente. Atualize a página depois de alterar filtros. O modo rigoroso pode impedir transições entre sites legítimos. Use a lista de permissões para um domínio de confiança. A restrição de scripts externos e a ocultação de avisos de cookies são opcionais. O bloqueio de pop-ups sem gesto e de esquemas externos continua mesmo ao pausar a filtragem. A lista de bloqueio personalizada filtra pedidos secundários e navegações interceptadas. Favoritos salvam a URL no aparelho. Evite favoritar endereços com dados de sessão.

Os contadores são locais e não medem anúncios individuais. O histórico opcional guarda somente os últimos 40 domínios bloqueados em memória. Cookies e dados de sites persistem até serem apagados. Pesquisas são enviadas ao DuckDuckGo. O acesso ao YouTube usa o próprio site. A atualização de filtros usa o jsDelivr e é manual ou diária ao abrir o app, quando habilitada. O código não injeta uma interface nativa em páginas externas. A interface JavaScript do painel existe somente no WebView local, com carregamentos externos bloqueados.

## Limites e testes
O filtro procura metadados de publicidade antes da reprodução por meio do AndroidX WebKit, além de filtrar pedidos e elementos visuais. Se o player ainda mostrar publicidade, tenta acionar o botão de pular quando disponível. Preserva velocidade, volume e posição do vídeo. Publicidade integrada ao fluxo do vídeo, patrocínios gravados, testes do YouTube, mudanças de formato, respostas de service workers e versões antigas do WebView podem escapar. Não há garantia de reprodução contínua ou ausência total de anúncios.

O teste Java roda na compilação. Para o teste de interface e respostas sintéticas, use Python 3, Playwright e CHROMIUM apontando para o executável do Chromium. Execute python3 tests/browser.py, python3 tests/youtube.py e python3 tests/redirects.py. Não há vídeos ou músicas nos testes. Para validar no aparelho, confira navegação, troca de vídeos, tela bloqueada, pausa manual, controles, fones desconectados, temporizador, encerramento da página e permissões por domínio. Não validado com tráfego real em Android.

## Compilação
Use JDK 17 ou 21, Android SDK 35 com Build Tools 35.0.0, Bash e zip. Defina ANDROID_HOME, KEYSTORE e KSPASS com o SDK, o arquivo de assinatura e a senha da chave e do keystore. Rode bash prepare.sh e bash build.sh. A chave privada não acompanha o projeto. Assinaturas diferentes não atualizam a instalação existente.

## Licenças
Código do Lume derivado do Aura 1.4, modificado em 26/12/2026 e distribuído sob GPL-3.0, texto em assets/LICENSE-list. Listas HaGeZi Multi Light, TIF Mini e Gambling Mini sem alteração, GPL-3.0, https://github.com/hagezi/dns-blocklists e https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/light-onlydomains.txt .
AndroidX sob Apache 2.0, texto em assets/LICENSE-androidx. lib/webkit.jar é classes.jar do WebKit 1.22.1 e lib/Pair.class vem do Core 1.2.0. Os AARs originais estão em https://dl.google.com/dl/android/maven2/androidx/webkit/webkit/1.22.1/webkit-1.22.1.aar e https://dl.google.com/dl/android/maven2/androidx/core/core/1.2.0/core-1.2.0.aar .

## Navegação no navegador interno
O modo rigoroso recusa novas janelas, transforma links comuns com target="_blank" em navegação na mesma janela e bloqueia tentativas de navegação por scripts. A proteção adicional depende dos recursos disponíveis no WebView. Links externos podem pedir confirmação mesmo com o modo rigoroso desligado. Sites permitidos, autenticação e o player têm exceções. Redirecionamentos HTTP no mesmo domínio ainda são aceitos. Alguns formulários, logins e botões que dependem de scripts podem parar de funcionar. Testes locais em Chromium com python tests/redirects.py e python tests/browser.py.
