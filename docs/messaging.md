# Processamento assíncrono de convites

## Objetivo

Desacoplar o registro de convites do processamento de e-mails,
permitindo a recuperação de entregas após indisponibilidades
temporárias da infraestrutura.

## Tecnologias

- Java 21.
- Spring Boot.
- Spring AMQP.
- RabbitMQ.
- PostgreSQL.
- Docker Compose.
- Testcontainers.

## Transactional Outbox

O registro do convite e a criação do evento de entrega
ocorrem na mesma transação PostgreSQL.

Os eventos são armazenados na tabela invitation_outbox.

O publicador utiliza reservas temporárias e seleção de registros
com FOR UPDATE SKIP LOCKED.

## Contrato de mensagem

O evento contém somente o identificador do Outbox
e a versão do contrato.

O token necessário à entrega permanece criptografado
no PostgreSQL.

## Topologia

| Recurso | Nome |
|---|---|
| Exchange | conectatea.invitation.exchange |
| Queue | conectatea.invitation.queue |
| Routing key | invitation.send |
| Dead letter exchange | conectatea.invitation.dlx |
| Dead letter queue | conectatea.invitation.dlq |

## Estados

- PENDING
- SENT
- CANCELLED
- DEAD_PENDING
- DEAD

## Política de recuperação

As falhas temporárias de entrega utilizam intervalos
progressivos de 10, 20, 40 e 80 segundos.

O limite padrão é de cinco tentativas de entrega.

Após o esgotamento, o evento é encaminhado à fila
de mensagens não processadas.

As publicações não confirmadas permanecem recuperáveis
por meio do Outbox.

## Consistência

A arquitetura utiliza entrega pelo menos uma vez.

O estado persistido permite ignorar mensagens de eventos
já concluídos.

Uma interrupção entre a aceitação pelo SMTP e a confirmação
da transação pode produzir uma entrega duplicada.

O aceite do convite continua sujeito ao controle
de utilização única.

## Segurança

Os eventos publicados não incluem tokens, CPF,
nomes de usuários ou endereços de e-mail.

O consumidor verifica a instituição, a disponibilidade
do convite e a situação do administrador responsável.

O ambiente experimental utiliza credenciais,
chaves e volumes independentes.

## Execução

```bash
bash ops/messaging/stack.sh check
bash ops/messaging/stack.sh up
bash ops/messaging/stack.sh ps
bash ops/messaging/stack.sh queues
```

## Monitoramento

```bash
bash ops/messaging/stack.sh db < ops/messaging/status.sql
```

## Experimentos

- Entrega normal.
- Indisponibilidade do RabbitMQ.
- Indisponibilidade do SMTP.
- Recuperação automática.
- Esgotamento de tentativas.
- Revogação de convites pendentes.
- Comparação de latência síncrona e assíncrona.

## Limitações

O publicador e o consumidor executam no backend principal.

O encaminhamento ao servidor SMTP ocorre enquanto
a transação de processamento está aberta.

O ambiente experimental utiliza uma única instância
do RabbitMQ.

A alta disponibilidade do broker, a retenção de eventos
concluídos e a operação independente do consumidor
devem ser avaliadas nas próximas etapas.