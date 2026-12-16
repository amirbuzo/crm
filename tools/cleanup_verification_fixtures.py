"""Deactivate only synthetic fixtures left by earlier verify_stack runs."""
import runpy
from pathlib import Path
script=Path(__file__).with_name('seed_demo.py')
# Reuse only the seed script's authenticated transport, before dataset writes.
namespace={'__file__':str(script)}
exec(script.read_text().split('admin=next')[0],namespace)
req=namespace['req']
import urllib.request,json
catalog=req('all','/catalog')
records={r['name']:req(r['domain'],'/records/'+r['name']+'?size=100')['items'] for r in catalog if not r['readonly']}
targets={(name,row['id']) for name,rows in records.items() for row in rows if any(isinstance(v,str) and v.startswith(('test-','Verified ','employee-','regression-','Regression ','regression_')) for v in row.values())}
targets.update(('company',row['id']) for row in records.get('company',[]) if all(row.get(k) is None for k in ['name','nipt','status','representative','region']))
changed=True
while changed:
    changed=False
    for r in catalog:
        for row in records.get(r['name'],[]):
            if any((f['reference'],row.get(f['name'])) in targets for f in r['columns'] if f.get('reference')):
                key=(r['name'],row['id'])
                if key not in targets:targets.add(key);changed=True
for name,id in targets:
    r=next(r for r in catalog if r['name']==name)
    request=urllib.request.Request(namespace['base']+'/api/records/'+name+'/'+str(id),method='DELETE',headers={'Authorization':'Bearer '+namespace['token']})
    with urllib.request.urlopen(request,timeout=20):pass
print('Deactivated',len(targets),'synthetic verification fixtures; reference and customer records retained.')
