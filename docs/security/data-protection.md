# Proteção de dados do ConectaTEA

## Objetivo

Reduzir a exposição de informações pessoais,
educacionais e médicas armazenadas pela aplicação.

## Arquitetura

A aplicação utiliza serviços criptográficos próprios
baseados nas APIs criptográficas do Java.

## Algoritmos

- AES-256-GCM para proteção reversível.
- HMAC-SHA-256 para índices de CPF.
- SecureRandom para geração de valores aleatórios.
- age para proteção dos backups.

## Contexto criptográfico

Os conteúdos protegidos são vinculados aos seguintes
elementos:

- Versão da chave.
- Identificador da instituição.
- Identificador do registro.
- Identificador do campo.

## Gerenciamento de chaves

As chaves são mantidas externamente ao repositório Git.

O armazenamento local utiliza arquivos com permissões
restritas.

A chave de criptografia e a chave de pesquisa são
independentes.

## Migração

A migration V30 adiciona colunas destinadas ao
armazenamento criptografado.

A migração inicial deve ser executada em uma cópia
restaurada do PostgreSQL.

A primeira fase mantém as colunas originais para
verificação da integridade.

A remoção das colunas originais depende da integração
completa dos fluxos de leitura e escrita.

## Recuperação

Os backups do PostgreSQL utilizam pg_dump e age.

As chaves possuem procedimento de backup independente.

A restauração deve ser testada em ambiente isolado.

## Exportações estatísticas

A exportação estatística utiliza faixas etárias.

Grupos com menos de dez integrantes são suprimidos.

O relatório individual permanece sujeito aos controles
de autorização e consentimento.

## Retenção

Sessões expiradas são elegíveis para remoção após
o período de retenção configurado.

O período inicial é de trinta dias.

Informações médicas e escolares permanecem preservadas
até a definição da política institucional aplicável.

## Limitações atuais

A presença de colunas criptografadas paralelas não
elimina a exposição das colunas originais.

A implantação definitiva depende da conclusão da
transição dos repositórios e da validação dos testes
de integração.

A exportação estatística requer avaliação adicional
do risco de reidentificação.

## Validação

- Testes unitários de criptografia.
- Testes de isolamento institucional.
- Testes de integridade.
- Testes de rotação.
- Testes de recuperação.
- Testes de regressão.
- Verificação da migração PostgreSQL.