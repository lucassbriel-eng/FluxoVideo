# Lume 1.0 beta

[Baixar o APK](https://github.com/lucassbriel-eng/FluxoVideo/raw/refs/heads/lume/Lume-1.0-beta.apk) · [Código-fonte](Lume-1.0-fonte.zip)

Beta experimental para Android 10+. Testado em JVM e Chromium com páginas simuladas. Ainda sem teste em aparelho Android.

SHA-256 do APK

    002d8fef8b6f6cca6ba67823165fe236a3f2f6bb57e149b43b8acc0672367f81

Projeto Android independente para Android 10 ou posterior, com navegador e player da versão móvel do YouTube.

## Primeiros passos

Use **Ativar proteção DNS** e autorize a VPN. O painel mostra as consultas recebidas. Em **Aplicativos**, configure exceções com a proteção desligada. Apps do perfil atual com permissão de Internet são agrupados por UID. A lista não é enviada a um servidor. O Lume não cobra assinatura e não inclui licença ou servidores do AdGuard.

O firewall descarta pacotes IPv4 e IPv6 dos aplicativos selecionados usando rotas padrão na VPN local. Atua enquanto o serviço estiver ativo. Os demais ficam fora do túnel. Evite selecionar serviços essenciais. O modo não é um bloqueio permanente. O firewall, o modo DNS, o proxy experimental e a VPN remota são mutuamente exclusivos. Para IKEv2, use um servidor próprio ou do seu provedor com autenticação de usuário e certificado público no Android 11 ou superior. O Android gerencia o perfil e suas credenciais. Confira a conexão nas configurações do sistema. Para excluí-lo, use Remover perfil.

A sessão privada usa um perfil separado do WebView e solicita sua exclusão ao encerrar. Se houver interrupção, o Lume tenta limpar perfis antigos na próxima abertura. Exige suporte a múltiplos perfis. A sessão não oculta seu IP. O filtro visual de banners, widgets e cookies atua nos navegadores integrados. Proteção de ameaças por lista de domínios HaGeZi TIF Mini, sem varredura de arquivos.

## YouTube no Chrome • HTTPS experimental

1. Desligue a proteção DNS. Toque em **YouTube no Chrome • HTTPS** e em **Salvar CA**.
2. No Android, procure **Instalar certificado** e selecione **Certificado de CA**. Instale somente o arquivo Lume-YouTube.crt gerado neste aparelho. Confirme a identidade solicitada pelo sistema.
3. Volte ao mesmo botão, escolha **Ativar** e autorize a VPN local. Feche e reabra o Chrome e visite m.youtube.com. Volte ao Lume para conferir os contadores. Zero respostas indica que o tráfego ainda não chegou ao filtro. Uma resposta filtrada pode conter vários campos de publicidade.
4. Se a conexão falhar, recarregue a página. Em caso de erro TLS, o Lume tenta passar as próximas conexões daquele endereço sem filtragem até reiniciar o serviço. Se persistir, desligue pela notificação e reabra o navegador. Nunca ignore alertas do navegador. Para encerrar o teste, remova a CA Lume YouTube nas credenciais de usuário do Android, inclusive antes de desinstalar o app.

O modo HTTPS substitui a VPN DNS. Solicita um proxy local para Chrome e variantes, Edge, Brave, Firefox, Samsung Internet, Opera, Vivaldi e Kiwi. A adesão depende do navegador e do sistema. O app nativo do YouTube fica fora da lista. O proxy processa os destinos das conexões e pode ler HTTP simples. Só termina TLS para youtube.com, m.youtube.com e www.youtube.com. Nesses endereços o Lume pode ler cookies e conteúdo em memória. Não grava as requisições. A chave da autoridade gerada localmente não é persistida. A chave do certificado de servidor fica no Android Keystore. O certificado precisa ser renovado após um ano. A instalação de uma CA afeta a confiança do perfil Android.

O filtro neutraliza nomes de campos de anúncios conhecidos antes que o player os interprete em respostas HTML e JSON sem compressão até 4 MiB. Respostas comprimidas, formatos novos, conteúdo em cache e anúncios integrados ao vídeo podem passar. Uploads, conexões persistentes e apps com regras próprias de certificado podem falhar. Testes com respostas simuladas e verificação TLS em JVM via bash tests/proxy.sh. Sem validação em Android físico ou YouTube ao vivo.

Para outros serviços, o modo DNS separado tem uma lista ampliada opcional HaGeZi Pro em Proteção. Pode bloquear sites inteiros. O modo HTTPS dispensa essa lista.

## Proteção do celular por DNS

Na tela inicial, toque em **Proteção do celular**, depois em **Continuar** e autorize a VPN no Android. Confira se aparece **DNS ATIVO**. Feche e reabra o Chrome para testar novas consultas. O mesmo botão desliga o serviço. Uma VPN anterior será desconectada. Após reiniciar o celular, confira se precisa ativar novamente.

A VPN local recebe apenas as consultas DNS enviadas ao endereço virtual 192.0.2.2 por UDP na porta 53. Usa o resolvedor do Android para as permitidas e responde NXDOMAIN às bloqueadas. Mantém um contador por sessão e não registra os domínios da VPN. O próprio Lume fica fora do túnel e aplica os filtros no navegador interno. As permissões pessoais têm prioridade. O botão de pausar no Lume é independente da VPN.

O bloqueio de apostas inclui HaGeZi Gambling Mini e a zona bet.br. As listas de anúncios e apostas podem ser atualizadas em Ajustes. Links curtos do TikTok e de afiliados podem parar de funcionar. Em Proteção, o bloqueio opcional de tiktok.com também afeta vídeos comuns. Para reverter um falso positivo, adicione o domínio em Permitir.

O filtro pode impedir que o destino carregue mesmo que o Chrome abra uma aba. DNS próprio, endereços em cache, DNS por TCP, IPs diretos, links que abrem apps e publicidade no mesmo domínio do conteúdo podem escapar. A VPN cobre o perfil Android em que foi ativada. Nesse modo DNS não há inspeção de HTTPS.

Testes locais com pacotes DNS simulados, listas, interface e Chromium. A VPN ainda precisa de validação em aparelho Android.

## Uso
Abra o YouTube pelo cartão da tela inicial, inicie o vídeo e aguarde o controle de mídia aparecer antes de minimizar. Para encerrar o áudio use o botão de parar ou feche a página no menu. O botão de relógio programa uma pausa. A janela flutuante está no menu da página. A disponibilidade depende do Android, da versão do WebView, da página e das regras de economia de bateria. Alguns provedores de login restringem navegadores incorporados.

Em Proteção, os filtros de página e rede podem ser ajustados individualmente. Atualize a página depois de alterar filtros. O modo rigoroso pode impedir transições entre sites legítimos. Use a lista de permissões para um domínio de confiança. A restrição de scripts externos e a ocultação de avisos de cookies são opcionais. O bloqueio de pop-ups sem gesto e de esquemas externos continua mesmo ao pausar a filtragem. A lista de bloqueio personalizada filtra pedidos secundários e navegações interceptadas. Favoritos salvam a URL no aparelho. Evite favoritar endereços com dados de sessão.

Os contadores são locais e não medem anúncios individuais. O histórico opcional guarda somente os últimos 40 domínios bloqueados em memória. Cookies e dados de sites persistem até serem apagados. Pesquisas são enviadas ao DuckDuckGo. O acesso ao YouTube usa o próprio site. A atualização de filtros usa o jsDelivr e é manual ou diária ao abrir o app, quando habilitada. O código não injeta uma interface nativa em páginas externas. A interface JavaScript do painel existe somente no WebView local, com carregamentos externos bloqueados.

## Limites e testes
O filtro procura metadados de publicidade antes da reprodução por meio do AndroidX WebKit, além de filtrar pedidos e elementos visuais. Se o player ainda mostrar publicidade, tenta acionar o botão de pular quando disponível. Preserva velocidade, volume e posição do vídeo. Publicidade integrada ao fluxo do vídeo, patrocínios gravados, testes do YouTube, mudanças de formato, respostas de service workers e versões antigas do WebView podem escapar. Não há garantia de reprodução contínua ou ausência total de anúncios.

O teste Java roda na compilação. Para o teste de interface e respostas sintéticas, use Python 3, Playwright e CHROMIUM apontando para o executável do Chromium. Execute python3 tests/browser.py, python3 tests/youtube.py e python3 tests/redirects.py. Não há vídeos ou músicas nos testes. Para validar no aparelho, confira navegação, troca de vídeos, tela bloqueada, pausa manual, controles, fones desconectados, temporizador, encerramento da página e permissões por domínio. Não validado com tráfego real em Android.

## Compilação
Use JDK 17 ou 21, Android SDK 35 com Build Tools 35.0.0, Bash e zip. Defina ANDROID_HOME, KEYSTORE e KSPASS com o SDK, o arquivo de assinatura e a senha da chave e do keystore. Rode bash build.sh. A chave privada não acompanha o projeto. Assinaturas diferentes não atualizam a instalação existente.

## Licenças
Código do Lume derivado do Aura 1.4, modificado em 25/12/2026 e distribuído sob GPL-3.0, texto em assets/LICENSE-list. Listas HaGeZi Multi Light, TIF Mini e Gambling Mini sem alteração, GPL-3.0, https://github.com/hagezi/dns-blocklists e https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/light-onlydomains.txt .
AndroidX sob Apache 2.0, texto em assets/LICENSE-androidx. lib/webkit.jar é classes.jar do WebKit 1.22.1 e lib/Pair.class vem do Core 1.2.0. Os AARs originais estão em https://dl.google.com/dl/android/maven2/androidx/webkit/webkit/1.22.1/webkit-1.22.1.aar e https://dl.google.com/dl/android/maven2/androidx/core/core/1.2.0/core-1.2.0.aar .

## Navegação no navegador interno
O modo rigoroso recusa novas janelas, transforma links comuns com target="_blank" em navegação na mesma janela e bloqueia tentativas de navegação por scripts. A proteção adicional depende dos recursos disponíveis no WebView. Links externos podem pedir confirmação mesmo com o modo rigoroso desligado. Sites permitidos, autenticação e o player têm exceções. Redirecionamentos HTTP no mesmo domínio ainda são aceitos. Alguns formulários, logins e botões que dependem de scripts podem parar de funcionar. Testes locais em Chromium com python tests/redirects.py e python tests/browser.py.
