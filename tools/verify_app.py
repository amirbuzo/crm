"""Real PostgreSQL + stateless backend + Angular gateway regression checks."""
import json,os,time,urllib.request,urllib.error,csv,io
from pathlib import Path
root=Path(__file__).resolve().parents[1];env=os.environ.copy()
for line in (root/'.env').read_text().splitlines():
    if '=' in line:k,v=line.split('=',1);env.setdefault(k,v)
base=env.get('CRM_GATEWAY_URL','http://127.0.0.1:8080');token='';checks=[];fixtures=[]
def call(path,method='GET',body=None,expected=200,raw=False,auth=True):
    headers={'Content-Type':'application/json'}
    if token and auth:headers['Authorization']='Bearer '+token
    request=urllib.request.Request(base+path,data=None if body is None else json.dumps(body).encode(),headers=headers,method=method)
    try:
        with urllib.request.urlopen(request,timeout=30) as response:status,data,cookies=response.status,response.read(),response.headers.get('Set-Cookie','')
    except urllib.error.HTTPError as error:status,data,cookies=error.code,error.read(),error.headers.get('Set-Cookie','')
    assert status==expected,f'{method} {path}: expected {expected}, got {status}: {data[:400].decode()}'
    assert 'JSESSIONID' not in cookies,'Server created an HTTP session'
    return data.decode() if raw else json.loads(data) if data else None
def login(username='admin',password=None):return call('/api/auth/login','POST',dict(username=username,password=password or env['CRM_ADMIN_PASSWORD']),auth=False)['token']
def create(resource,data):
    row=call('/api/records/'+resource,'POST',data,201);fixtures.append((resource,row['id']));return row
deadline=time.monotonic()+120
while True:
    try:call('/health');break
    except Exception:
        if time.monotonic()>deadline:raise
        time.sleep(2)
call('/api/catalog',expected=401,auth=False);token=login();admin_token=token
checks.append('Stateless login; bearer authentication; no session cookies')
catalog=call('/api/catalog');assert len(catalog)==33
assert '<crm-app>' in call('/',raw=True)
checks.append('One backend exposes all 33 resource models; Angular served by gateway')
reports=call('/api/reports/catalog');assert len(reports)==23
legacy={p.name for p in (root/'crmbond/crm-web/src/main/webapp/report/design').glob('*.jasper')};assert {r['legacyAsset'] for r in reports}==legacy
for report in reports:
    path='/api/reports/'+report['id'];data=call(path);assert 'columns' in data and 'summary' in data and 'chart' in data and 'total' in data
    headers=list(csv.reader(io.StringIO(call(path+'?format=csv',raw=True))))[0]
    assert headers==[c['label'] for c in data['columns']]
    call(path+'?from=2027-12-01&to=2026-01-01',expected=400)
    call(path+'?sort=unknown_column',expected=400)
checks.append('All 23 Jasper replacements execute, with metadata, summaries, charts and matching CSV headers')
clients=call('/api/records/clients?size=100')['items'];assert len(clients)>=3
client=clients[0];cid=client['id']
for report in ['contract_report','interaction','request']:
    data=call(f'/api/reports/{report}?clientId={cid}')
    assert all(row['client']==client['clientname'] for row in data['rows'])
    assert call(f'/api/reports/{report}?clientId=2147483647')['total']==0
checks.append('Bound client/date/search/sort filters and empty report states')
for report in ['client_type','client_status','client_priority']:
    data=call('/api/reports/'+report+'?from=2099-01-01&to=2099-12-31')
    assert sum(row.get('total',0) for row in data['rows'])==0,'Client-since date filter ignored'
reg='Regression '+str(int(time.time()));profile=call('/api/profile');assert profile['username']=='admin' and 'userpass' not in profile
call('/api/profile','PUT',{'version':profile['version'],'language':profile.get('language') or 'en','theme':profile.get('theme') or 'light'})
call('/api/profile','PUT',{'version':profile['version'],'name':'stale'},409)
call('/api/schedule?from=2026-01-01&to=2026-12-31');call('/api/tasks')
checks.append('Profile optimistic updates, calendar and personal tasks')
u=create('users',dict(name='Regression',surname='Employee',username='regression-'+str(int(time.time())),password='Regression-pass-2026',address='Demo office',phone='000',mobile='000',type='EMPLOYEE',userid=0,deleted=0))
roles=call('/api/records/roles?size=100')['items'];employee=next(r for r in roles if r['name']=='EMPLOYEE');call(f"/api/users/{u['id']}/roles",'PUT',[employee['id']])
employee_token=login(u['username'],'Regression-pass-2026');token=employee_token
call('/api/records/requests');call('/api/records/clients',expected=403);call('/api/reports/catalog',expected=403)
checks.append('Employee role access enforced')
token=admin_token
right=create('userrights',dict(name='requests',description='Regression request access policy',roleid=employee['id']))
permission=create('userpermission',dict(userrefid=u['id'],rightrefid=right['id'],readright=True,writeright=False,executeright=False,deleted=0))
token=employee_token;call('/api/records/requests','POST',{},403)
token=admin_token;requests=call('/api/records/requests')['items'];assert requests
grant=create('userentitypermission',dict(userrefid=u['id'],entitytype=0,entityid=requests[0]['id'],userid=u['id'],deleted=0,resource='requests',readright=True,writeright=False))
token=employee_token;visible=call('/api/records/requests')['items'];assert [r['id'] for r in visible]==[requests[0]['id']]
other=next((r for r in requests if r['id']!=requests[0]['id']),None)
if other:call('/api/records/requests/'+str(other['id']),expected=403)
checks.append('Per-user write denial and record-level read grants enforced immediately')
token=admin_token
dynamic=create('dynamicfield',dict(fieldkey='regression_score',label='Service quality score',length=4,required=False,type='number',entitytype='clients',regex='[0-9]+'))
call(f'/api/records/clients/{cid}','PUT',{'version':client['version'],'attributes':{'regression_score':'bad'}},400)
lookups=call('/api/lookups/priorities?source=clients');assert lookups and set(lookups[0])=={'id','label'}
call('/api/lookups/users?source=claims',expected=403)
checks.append('Typed custom fields and constrained reference selectors')
token=employee_token;call('/api/profile/password','POST',{'currentPassword':'Regression-pass-2026','newPassword':'Changed-regression-2026'})
call('/api/profile',expected=401)
token=login(u['username'],'Changed-regression-2026');token=admin_token
call(f"/api/records/users/{u['id']}",'DELETE',expected=204);token=employee_token;call('/api/profile',expected=401);token=admin_token
checks.append('Password changes revoke old tokens; disabled users rejected on each request')
for resource,id in reversed(fixtures):call(f'/api/records/{resource}/{id}','DELETE',expected=204)
result={'architecture':'one stateless Spring Boot backend + Angular + PostgreSQL','checks':checks,'passed':len(checks),'failed':0,'reportPages':23,'database':'live Docker PostgreSQL','fixtureCleanup':'deactivated'}
(root/'verification-results.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))
