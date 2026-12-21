# Etapa 18.5 | Segurança e recuperação

## Primeiro ensaio local
Na raiz, execute `bash ops/validate.sh` com o backend final parado e o banco de desenvolvimento saudável. Requer Bash, Docker Compose recente, Python 3, Java 21, age, .env.final e as chaves existentes. Não rode com sudo. O roteiro foi feito para a instalação existente da branch security-resilience no commit 85fb54e4, com o primeiro patch aplicado. Nunca envie .env.final, chaves, dumps ou a saída integral de config/inspect.

O roteiro valida a composição local e o modelo VPN, inicia apenas o Postgres protegido sem publicar a porta, gera o backup, testa restauração e contagens, executa duas classes Maven, reconstrói a aplicação e verifica os headers. O banco de desenvolvimento continua em 127.0.0.1:5432. A recriação do Postgres final pode substituir o container parado. O volume pré-existente é externo. A inicialização da API pode executar Flyway. Não use down -v.

A validação recusa outro volume, outro banco e troca de versão. O ambiente existente usa conectatea_cutover com chave ativa v2 e ALLOW_CUTOVER=false. O roteiro preserva as duas chaves e inclui retention, verification e cutover na sequência original. Não inicia nova transição. O mecanismo Flyway continua com sua configuração original. Se a montagem divergir, investigue antes de continuar. O script requer os containers anteriores e não provisiona servidor novo.

Se o backend já subiu, rode bash ops/stack.sh ps e bash ops/verify.sh para repetir somente os testes HTTP. Para o conjunto completo de testes use bash ./mvnw -B test. Teste com contas fictícias de escolas distintas, documento privado e consentimento revogado. Confirme leitura da informação protegida após o login. Confira acesso a fotos, relatórios, login e cookies. Em ambiente local o Mailpit continua no loopback.

## Logs e limites
A composição limita o console Java a data, nível e classe, omitindo mensagem e exceção. Isso reduz detalhes de diagnóstico. Preserve auditoria de negócio. O teste consulta um marcador sintético no console de dois containers. Não demonstra ausência de vazamentos em todos os erros, bibliotecas, históricos ou destinos de log. O Nginx mantém logs de erro. A CSP limita enquadramento, objetos e base de URLs. Não cobre scripts.

## Operação e recuperação
Use bash ops/backup.sh com o banco protegido saudável. A saída padrão contém o caminho da cópia criptografada em ~/.local/state/conectatea/backups. Agende a partir da raiz no servidor com cron ou systemd e monitore falhas. Exemplo de cron do usuário com caminho absoluto ajustado à instalação

    15 2 * * * cd "$HOME/Documents/conectatea-api" && /usr/bin/bash ops/backup.sh

Mantenha a chave privada fora do servidor em produção. Guarde as chaves de dados v1/v2 e lookup separadamente com controle de acesso. Nunca versione segredos. Copie backups para armazenamento externo protegido. Defina retenção institucional antes de automatizar expurgo. Não há remoção automática de arquivos. A cópia cobre apenas a base conectatea_cutover do volume protegido, sem arquivos externos, papéis globais ou chaves.

Em host isolado use bash ops/restore-test.sh caminho.dump.age com uma cópia própria confiável. AGE_IDENTITY substitui o caminho da identidade privada. O ensaio cria um PostgreSQL sem rede, restaura e remove apenas esse container e seu volume anônimo ao terminar. COMPARE_LIVE=1 compara contagens públicas com a origem sem gravações concorrentes. Isso não comprova igualdade de conteúdo nem leitura das colunas cifradas. Registre tamanho, tempos, versão, contagens e teste de leitura em cópia isolada antes de considerar o plano de recuperação completo. Não restaure sobre a origem.

## VPN no deploy
A sobreposição VPN é um modelo de demonstração. Exige servidor Linux dedicado, dados sintéticos, rede Tailscale com MagicDNS e HTTPS, MFA, aprovação de dispositivos, política restritiva e firewall IPv4/IPv6. Revise policy.example.json em rede dedicada. Retire permissões amplas sobrepostas, preserve administração privada e atribua a tag somente ao servidor. Não habilite Funnel nem proxy público. Nomes DNS em certificados podem ser públicos.

Em servidor já provisionado com o mesmo estado validado, exporte VPN_HOST com o DNS completo real e CT_VPN=1. Confira bash ops/stack.sh check antes de bash ops/stack.sh up. Verifique que só o frontend publica 127.0.0.1:8088. Em seguida execute tailscale serve --bg http://127.0.0.1:8088 e confira tailscale serve status e tailscale funnel status. O modo VPN remove portas do Mailpit e exige cookies Secure. A entrega real de convites requer SMTP institucional. Não aplique esse roteiro automaticamente em servidor vazio.

De outro computador, exporte VPN_HOST e rode bash ops/check-vpn.sh inside com VPN autorizada. Teste login e escola. Rode bash ops/check-vpn.sh outside sem VPN em outra rede funcional e com dispositivo sem autorização. Confira separadamente que o endereço público do próprio servidor não abre o sistema em IPv4 ou IPv6. Falha DNS sozinha não prova bloqueio pelo IP. Ao desligar um profissional, remova seu acesso VPN, desative a conta e revogue sessões.

## Matriz STRIDE e evidências
Registre em cada ensaio data, commit, ambiente, resultado observado e evidência sem dados pessoais.

| Ameaça | Ensaio | Critério |
|---|---|---|
| Identidade falsa | Pedido anônimo ao perfil | 401 sem token |
| Adulteração | Restauração de cópia truncada de teste | Falha sem afetar origem |
| Repúdio | Exportar PDF fictício | Evento de auditoria correlacionável |
| Divulgação | Acesso de outra escola e convite sintético | Sem dados indevidos ou token no log |
| Indisponibilidade | Ensaio em banco isolado | Migrações e contagens conferidas |
| Elevação de privilégio | Professor solicita lista administrativa | 403 sem lista |
