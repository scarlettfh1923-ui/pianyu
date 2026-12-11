"""Catch Android 14+ JobScheduler manifest/API contract regressions before release."""
from pathlib import Path
from xml.etree import ElementTree as E
root=Path('app/src/main'); ns='{http://schemas.android.com/apk/res/android}'
manifest=E.parse(root/'AndroidManifest.xml').getroot(); permissions={p.get(ns+'name') for p in manifest.findall('uses-permission')}
services={p.get(ns+'name'):p for p in manifest.findall('./application/service')}
files=list((root/'java').rglob('*.java'))
for p in files:
    source=p.read_text()
    if '.setRequiredNetworkType(' in source or '.setRequiredNetwork(' in source:
        assert 'android.permission.ACCESS_NETWORK_STATE' in permissions, f'{p.name}: missing required network permission'
        print('PASS scheduler manifest: network constraint permission for '+p.name)
    if '.setPersisted(true)' in source:
        assert 'android.permission.RECEIVE_BOOT_COMPLETED' in permissions, f'{p.name}: missing boot permission'
        print('PASS scheduler manifest: persisted job permission for '+p.name)
for name in ['.PeriodicReview','.ReminderJob']:
    assert services[name].get(ns+'permission')=='android.permission.BIND_JOB_SERVICE'
    print('PASS scheduler manifest: protected service '+name)
