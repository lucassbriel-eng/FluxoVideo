# Minha Central para Fire OS

Instale o APK e as três edições de voz do repositório. Os atalhos funcionam sem conta AWS. A sintonia usa a Rádio Voz. As buscas abrem resultados no Navegador Voz ou no YouTube modificado. Em jogos e TV, a busca inclui Multicanais. Para restringir a pesquisa, salve um domínio preferido. Não há seleção automática de transmissão ou vídeo.

## Alexa privada em português brasileiro
1. No [console da Alexa](https://developer.amazon.com/alexa/console/ask), crie uma skill Custom privada pt-BR com infraestrutura própria e copie o Skill ID. Use a mesma conta Amazon do Fire Stick. Não publique a skill. Ela compartilha uma única TV entre os testadores.
2. Em Interaction Model, JSON Editor, importe skill.json e use Save e Build Model.
3. Se aceitar os custos de uso da AWS, crie uma pilha no [CloudFormation em Norte da Virgínia](https://console.aws.amazon.com/cloudformation/home?region=us-east-1) usando central.json, o Skill ID e uma chave aleatória privada de 32 caracteres alfanuméricos. Não compartilhe essa chave. O modelo cria uma função Lambda com URL pública protegida no código por essa chave, uma função IAM e uma tabela DynamoDB. A função só aceita comandos da skill definida. A URL aceita consultas por HTTPS. Uma URL pública pode gerar custos até com tentativas inválidas.
4. Em Outputs, copie ARN para Endpoint, AWS Lambda ARN, Default Region da skill. Salve e ative o teste em Development. Não distribua a skill.
5. Na TV, abra Minha Central e preencha o Endereço da função e o código privado. Conecte. O app consulta a fila a cada seis segundos enquanto ligado, cerca de 14.400 consultas por dia. A tabela mantém o último pedido em texto, válido por 60 segundos. O DynamoDB pode levar dias para remover itens expirados.
6. Diga “Alexa, abrir minha central” e depois “tocar a rádio Portal FM”, “abrir o jogo do Galo”, “abrir o programa Jornal Nacional” ou “buscar no YouTube louvores”. Use “Alexa, peça à minha central para tocar a rádio Portal FM” para tentar a frase única.
7. O sistema pode impedir abrir um app em segundo plano. Nesse caso, reabra Minha Central em até um minuto. Se o sistema matar o serviço, reconecte. Para encerrar, desconecte no app. Para remover os recursos, exclua a pilha e a skill.
