import unittest
from guard import validate, VOLUME, URL


class GuardTest(unittest.TestCase):
    def setUp(self):
        self.env = {'SPRING_DATASOURCE_URL':URL, 'APP_PRIVACY_ENABLED':'true',
                    'APP_PRIVACY_ACTIVEKEYVERSION':'2',
                    'APP_PRIVACY_ALLOWCUTOVER':'false', 'APP_PRIVACY_RETENTION_ENABLED':'true',
                    'APP_PRIVACY_LOOKUPMIGRATION_ENABLED':'false',
                    'APP_PRIVACY_VERIFICATION_ENABLED':'false', 'APP_PRIVACY_MIGRATION_ENABLED':'false',
                    'APP_PRIVACY_ENCRYPTIONKEYFILE':'/run/secrets/data-encryption-v1',
                    'APP_PRIVACY_ENCRYPTIONKEYV2FILE':'/run/secrets/data-encryption-v2',
                    'APP_PRIVACY_LOOKUPKEYFILE':'/run/secrets/data-lookup-v1',
                    'SPRING_DATA_REDIS_HOST':'redis'}
        target = '/var/lib/postgresql/data'
        self.db = {'Mounts':[{'Destination':target,'Name':VOLUME}]}
        self.app = {'Config':{'Env':[k+'='+v for k,v in self.env.items()]}}
        self.services = {'postgres':{'volumes':[{'source':'postgres-protected-test','target':target}]},
                         'redis':{}, 'mailpit':{}, 'backend':{'environment':self.env},
                         'frontend':{'ports':[{'host_ip':'127.0.0.1'}]}}
        self.cfg = {'name':'conectatea-final','services':self.services,
                    'volumes':{'postgres-protected-test':{'external':True,'name':VOLUME}}}

    def check(self, vpn=False):
        validate(self.cfg,self.db,self.app,'2',vpn)

    def test_local(self):
        self.check()

    def test_wrong_volume(self):
        self.db['Mounts'][0]['Name']='postgres-data'
        self.assertRaises(SystemExit,self.check)

    def test_port(self):
        self.services['postgres']['ports']=[{'host_ip':'127.0.0.1'}]
        self.assertRaises(SystemExit,self.check)

    def test_public(self):
        self.services['frontend']['ports'][0]['host_ip']='0.0.0.0'
        self.assertRaises(SystemExit,self.check)

    def test_key(self):
        self.env['APP_PRIVACY_ACTIVEKEYVERSION']='1'
        self.assertRaises(SystemExit,self.check)

    def test_database(self):
        self.env['SPRING_DATASOURCE_URL']='jdbc:postgresql://postgres:5432/conectatea'
        self.assertRaises(SystemExit,self.check)

    def test_cutover_blocked(self):
        self.env['APP_PRIVACY_ALLOWCUTOVER']='true'
        self.assertRaises(SystemExit,self.check)

    def test_retention_required(self):
        self.env['APP_PRIVACY_RETENTION_ENABLED']='false'
        self.assertRaises(SystemExit,self.check)

    def test_existing_database(self):
        self.app['Config']['Env'].append('SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/conectatea')
        self.assertRaises(SystemExit,self.check)

    def test_vpn(self):
        self.assertRaises(SystemExit,self.check,True)
        self.env['APP_COOKIE_SECURE']='true'
        self.check(True)
        self.services['mailpit']['ports']=[{'host_ip':'127.0.0.1'}]
        self.assertRaises(SystemExit,self.check,True)


if __name__ == '__main__':
    unittest.main()
