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