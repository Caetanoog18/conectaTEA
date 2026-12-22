# Concorrência e paralelismo

## Objetivo

Avaliar mecanismos de concorrência, integridade transacional
e processamento paralelo utilizados no ConectaTEA.

## Ambiente de desenvolvimento

- Java 21 como versão alvo.
- Spring Boot.
- PostgreSQL 17.
- JUnit.
- Testcontainers.
- Docker.
- Python 3.

A versão efetivamente utilizada pela JVM durante cada
experimento deve ser registrada juntamente com os resultados.

## Integridade transacional

Os testes de integração exercitam operações concorrentes
sobre convites em uma instância isolada do PostgreSQL.

Os cenários implementados incluem:

- Aceitação concorrente de convites.
- Atualização condicional.
- Convites revogados.
- Convites expirados.
- Reversão de transações.

## Estratégias de controle

O laboratório transacional compara:

- Atualização sem proteção.
- Controle otimista por versão.
- Controle pessimista com SELECT FOR UPDATE.
- Atualização atômica.

As tabelas experimentais são criadas exclusivamente
no banco de testes e removidas ao final dos experimentos.

## Gerenciamento de tarefas

Os experimentos utilizam:

- ExecutorService.
- ThreadPoolExecutor.
- ArrayBlockingQueue.
- CompletableFuture.
- CountDownLatch.
- CyclicBarrier.
- Semaphore.
- Virtual Threads.

## Segurança

Os testes exercitam a rejeição de tarefas,
o cancelamento de operações pendentes,
a limpeza de contexto local e a limitação de concorrência.

Os componentes experimentais utilizam dados sintéticos.

Os mecanismos de autorização da aplicação permanecem
responsáveis pela validação das permissões de acesso.

## Benchmark

O laboratório compara processamento sequencial,
processamento em pools de tamanho fixo e operações
de espera utilizando Platform Threads e Virtual Threads.

Cada configuração utiliza 64 tarefas.

São executadas duas rodadas de aquecimento
e cinco rodadas de medição por configuração.

A ordem das configurações é modificada
entre as rodadas.

## Execução dos testes

```bash
./mvnw \
  -Dtest=InvitationConcurrencyIntegrationTest,LockingStrategyIntegrationTest,ExecutorSafetyTest \
  test
```

## Execução do benchmark

```bash
bash performance/concurrency/run.sh
```

## Métricas

- Mediana do tempo de execução.
- Desvio padrão do tempo de execução.
- Tarefas por segundo.
- Mediana dos percentis P95 e P99 por rodada.
- Aceleração relativa à execução sequencial.
- Eficiência paralela.

## Limitações

O benchmark utiliza processamento computacional sintético
e operações simuladas de espera.

Os resultados caracterizam o ambiente experimental utilizado.

A geração paralela de relatórios, o processamento distribuído
e a escalabilidade horizontal devem ser avaliados
em experimentos específicos.

## Reprodutibilidade

Os resultados são armazenados localmente em:

```text
performance/concurrency/results/
```

Cada execução registra a versão da JVM,
o processador, a memória e a revisão Git.

Os resultados experimentais devem ser interpretados
considerando a carga do sistema e os recursos disponíveis.

## Concorrência aplicada ao domínio

O cadastro de estudantes utiliza controle otimista de concorrência
por meio do mecanismo de versionamento do Hibernate.

A coluna row_version armazena a versão atual de cada registro.

Durante a edição, o cliente envia a versão recebida na consulta
do estudante. A aplicação compara essa versão com aquela
persistida no PostgreSQL.

Em caso de divergência, a API retorna HTTP 409 com o código
STUDENT_VERSION_CONFLICT.

O Hibernate também verifica a versão durante a persistência,
protegendo operações de escrita sobrepostas.

### Integridade de cadastros

Os testes de integração utilizam transações independentes
para verificar restrições de unicidade envolvendo:

- CPF de usuários.
- CPF de estudantes por instituição.
- Matrícula por instituição.
- Vínculos profissionais ativos.

### Isolamento institucional

Os testes verificam a possibilidade de utilizar os mesmos
identificadores de cadastro em instituições distintas,
respeitando as regras de unicidade de cada entidade.

As consultas devem considerar a instituição correspondente
ao registro solicitado.

### Consistência do cache

A contagem de estudantes utiliza chaves do Redis compostas
pelo identificador da instituição e pela versão da contagem.

A criação e a exclusão de estudantes alteram a versão
mantida pelo PostgreSQL.

Uma gravação atrasada associada à versão anterior permanece
isolada da chave utilizada pelas consultas posteriores.

### Experimentos de integração

Os testes utilizam PostgreSQL e Redis isolados por Testcontainers.

Os cenários incluem atualizações concorrentes,
revogação de vínculos, cadastros simultâneos
e gravações atrasadas no cache.

Os testes utilizam dados sintéticos.