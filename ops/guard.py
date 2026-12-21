import json
import os
from pathlib import Path
import subprocess
import sys

VOLUME = 'conectatea-final_postgres-protected-test'
URL = 'jdbc:postgresql://postgres:5432/conectatea_cutover'


def require(ok, message):
    if not ok:
        raise SystemExit('Interrompido: ' + message)


def validate(cfg, db, app, version, vpn):
    services = cfg['services']
    require(cfg['name'] == 'conectatea-final', 'projeto incorreto')
    require(set(services) == {'postgres','backend','mailpit','frontend','redis'}, 'serviços inesperados')
    for name, service in services.items():
        ports = service.get('ports') or []
        require(not ports or name in (['frontend'] if vpn else ['frontend', 'mailpit']), 'porta de ' + name)
        require(all(p.get('host_ip') == '127.0.0.1' for p in ports), 'porta fora do loopback')
    require(len(services['frontend']['ports']) == 1, 'porta do frontend')
    vol = cfg['volumes']['postgres-protected-test']
    require(vol.get('external') and vol['name'] == VOLUME, 'volume externo')
    target = '/var/lib/postgresql/data'
    require([v.get('source') for v in services['postgres']['volumes'] if v['target'] == target] ==
            ['postgres-protected-test'], 'volume calculado')
    require([v.get('Name') for v in db['Mounts'] if v['Destination'] == target] == [VOLUME],
            'volume do container anterior diverge. Não trocar volumes.')
    old = dict(x.split('=',1) for x in app['Config']['Env'] if '=' in x)
    env = services['backend']['environment']
    require(old.get('SPRING_DATASOURCE_URL') == env.get('SPRING_DATASOURCE_URL') == URL,
            'banco diferente, verificar cutover')
    require(old.get('APP_PRIVACY_ENABLED') == env.get('APP_PRIVACY_ENABLED') == 'true','privacidade')
    require(old.get('APP_PRIVACY_ACTIVEKEYVERSION') == version ==
            env.get('APP_PRIVACY_ACTIVEKEYVERSION') == '2', 'esperada chave ativa v2')
    require(old.get('APP_PRIVACY_ALLOWCUTOVER') == env.get('APP_PRIVACY_ALLOWCUTOVER') ==
            'false', 'ALLOW_CUTOVER precisa permanecer false')
    for key in ('LOOKUPMIGRATION_ENABLED', 'VERIFICATION_ENABLED'):
        require(env.get('APP_PRIVACY_' + key) == 'false', key)
    require(env.get('APP_PRIVACY_RETENTION_ENABLED') == 'true', 'retenção desativada')
    require(env.get('APP_PRIVACY_MIGRATION_ENABLED') == 'false','migração ativa')
    require(env.get('SPRING_DATA_REDIS_HOST') == 'redis','Redis')
    require(not vpn or env.get('APP_COOKIE_SECURE') == 'true','cookie VPN')
    for field, name in [('ENCRYPTIONKEYFILE','data-encryption-v1'),
                        ('ENCRYPTIONKEYV2FILE','data-encryption-v2'),('LOOKUPKEYFILE','data-lookup-v1')]:
        require(env.get('APP_PRIVACY_'+field) == '/run/secrets/'+name, 'chave ' + name)


def inspect(service):
    return json.loads(subprocess.check_output(['docker','inspect','conectatea-final-'+service+'-1']))[0]


if __name__ == '__main__':
    cfg = json.load(sys.stdin)
    validate(cfg, inspect('postgres'), inspect('backend'), os.environ['ACTIVE_KEY_VERSION'],
             os.getenv('CT_VPN') == '1')
    for name in ['data-encryption-v1','data-encryption-v2','data-lookup-v1']:
        path = Path(cfg['secrets'][name]['file'])
        require(path.is_file() and path.stat().st_size and not path.stat().st_mode & 0o077,
                'verifique arquivo e permissões de ' + name)
    print('OK: volume protegido, banco conectatea_cutover, Redis, portas e chave ativa v'+os.environ['ACTIVE_KEY_VERSION'])
