"""Verify live persona access and dashboard calculations, including record grants."""
import json,os,time,secrets,urllib.request,urllib.error,datetime
from pathlib import Path
root=Path(__file__).resolve().parents[1];env=os.environ.copy()
for line in (root/'.env').read_text().splitlines():
    if '=' in line:k,v=line.split('=',1);env.setdefault(k,v)
base=env.get('CRM_GATEWAY_URL','http://127.0.0.1:8080');token='';checks=[];fixtures=[]
def call(path,method='GET',body=None,status=200):
    request=urllib.request.Request(base+'/api'+path,method=method,data=None if body is None else json.dumps(body).encode(),headers={'Content-Type':'application/json',**({'Authorization':'Bearer '+token} if token else {})})
    try:
        with urllib.request.urlopen(request,timeout=30) as response:code,data=response.status,response.read();assert 'JSESSIONID' not in response.headers.get('Set-Cookie','')
    except urllib.error.HTTPError as error:code,data=error.code,error.read()
    assert code==status,f'{method} {path}: {code}, expected {status}: {data[:250].decode()}'
    return json.loads(data) if data else None
def login(username,password):
    global token
    token='';token=call('/auth/login','POST',{'username':username,'password':password})['token'];return token
def rows(resource):return call('/records/'+resource+'?size=100')['items']
def create(resource,data):
    row=call('/records/'+resource,'POST',data,201);fixtures.append((resource,row['id']));return row
deadline=time.monotonic()+90
while True:
    try:
        with urllib.request.urlopen(base+'/health',timeout=5) as response:assert response.status==200
        break
    except Exception:
        if time.monotonic()>deadline:raise
        time.sleep(2)
try:
    for username,key,workspace,allowed,denied in [
        ('service.demo','CRM_SERVICE_DEMO_PASSWORD','service',{'company','clients','claims','contracts','requests','interactionservices'},{'users','roles','potentialclients','events','userpermission'}),
        ('marketing.demo','CRM_MARKETING_DEMO_PASSWORD','marketing',{'potentialclients','potentialcontacts','events','referenca'},{'clients','company','contracts','claims','requests','users'}),
        ('administrator.demo','CRM_ADMINISTRATOR_DEMO_PASSWORD','administration',{'users','roles','userpermission','dynamicfield','clients','potentialclients'},set()),
    ]:
        login(username,env[key]);catalog={r['name'] for r in call('/catalog')};assert allowed<=catalog and not (denied&catalog)
        for resource in denied:call('/records/'+resource,status=403)
        for days in [30,90,365]:
            dashboard=call('/dashboard?days='+str(days));assert dashboard['workspace']==workspace and dashboard['days']==days
            assert dashboard['user']['username']==username and dashboard['widgets'] and dashboard['kpis']
            assert all(w['resource'] in catalog for w in dashboard['widgets'])
            assert all(a['resource'] in catalog for a in dashboard['actions'])
            assert all(k['resource'] in catalog for k in dashboard['kpis'])
            queue=next((w for w in dashboard['widgets'] if w['id']=='request_queue'),None)
            if queue:
                assert len(queue['rows'])<=6
                assert [(r['opened'],r['id']) for r in queue['rows']]==sorted([(r['opened'],r['id']) for r in queue['rows']],reverse=True),'Recent request queue must be newest first'
            assert 'userpass' not in json.dumps(dashboard) and 'password' not in json.dumps(dashboard).lower()
            if workspace=='marketing':
                assert not {'contracts','open_requests','clients','users'}&{k['id'] for k in dashboard['kpis']}
                assert not {'contract_value','team_workload','recent_activity'}&{w['id'] for w in dashboard['widgets']}
            for metric in dashboard['kpis']:
                if metric['id'] in ['clients','prospects','users']:assert metric['value']==call('/records/'+metric['resource'])['total']
                if metric['id']=='open_requests':assert metric['value']==len([r for r in rows('requests') if r['status'] not in [1,2]])
                if metric['id']=='contracts':
                    now=datetime.datetime.fromisoformat(dashboard['generatedAt'])
                    assert metric['value']==len([r for r in rows('contracts') if r['status']==0 and datetime.datetime.fromisoformat(r['datestarted'])<=now<=datetime.datetime.fromisoformat(r['datefinished'])])
        call('/dashboard?days=10',status=400)
        checks.append(username+': role boundaries, all three periods, dashboard links and KPI counts')
    login('service.demo',env['CRM_SERVICE_DEMO_PASSWORD']);assert call('/tasks');checks.append('Service account has assigned work')
    login('marketing.demo',env['CRM_MARKETING_DEMO_PASSWORD']);assert any(r['userassign'] for r in rows('potentialcontacts'));checks.append('Marketing portfolio includes assigned contacts and follow-ups')
    admin_token=login('admin',env['CRM_ADMIN_PASSWORD']);role=next(r for r in rows('roles') if r['name']=='CRM_SERVICE')
    temp=secrets.token_urlsafe(18)
    user=create('users',dict(name='Dashboard',surname='Regression',username='dashboard-regression-'+str(int(time.time())),password=temp,address='Demo',phone='000',mobile='000',type='CRM_SERVICE',userid=0,deleted=0))
    call(f"/users/{user['id']}/roles",'PUT',[role['id']]);client=rows('clients')[0]
    create('userentitypermission',dict(userrefid=user['id'],entitytype=0,entityid=client['id'],userid=user['id'],deleted=0,resource='clients',readright=True,writeright=False))
    right=create('userrights',dict(name='requests',description='Dashboard regression restriction',roleid=role['id']))
    create('userpermission',dict(userrefid=user['id'],rightrefid=right['id'],readright=False,writeright=False,executeright=False,deleted=0))
    login(user['username'],temp);dashboard=call('/dashboard?days=365');assert next(c['value'] for c in dashboard['kpis'] if c['id']=='clients')==1
    assert all(c['resource']!='requests' for c in dashboard['kpis']) and all(w['resource']!='requests' for w in dashboard['widgets'])
    assert all(a['resource']!='requests' for a in dashboard['actions'])
    checks.append('Dashboard honors per-record client allowlist and explicit request read denial')
finally:
    login('admin',env['CRM_ADMIN_PASSWORD'])
    for resource,id in reversed(fixtures):call('/records/'+resource+'/'+str(id),'DELETE',status=204)
result={'passed':len(checks),'failed':0,'target':'Live Docker PostgreSQL + stateless backend + Angular gateway','checks':checks}
(root/'dashboard-verification.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))
