"""Live regression checks for dashboard filters, staff and interaction workflows.

Uses local .env credentials without printing them; deactivates its fixtures.
"""
import datetime,json,os,secrets,time,urllib.request,urllib.error,urllib.parse
from pathlib import Path
root=Path(__file__).resolve().parents[1];env=os.environ.copy()
for line in (root/'.env').read_text().splitlines():
    if '=' in line:k,v=line.split('=',1);env.setdefault(k,v)
base=env.get('CRM_GATEWAY_URL','http://127.0.0.1:8080');token='';checks=[];fixtures=[]
def call(path,method='GET',body=None,status=200):
    req=urllib.request.Request(base+'/api'+path,method=method,data=None if body is None else json.dumps(body).encode(),headers={'Content-Type':'application/json',**({'Authorization':'Bearer '+token} if token else {})})
    try:
        with urllib.request.urlopen(req,timeout=30) as response:code,data=response.status,response.read();assert 'JSESSIONID' not in response.headers.get('Set-Cookie','')
    except urllib.error.HTTPError as e:code,data=e.code,e.read()
    assert code==status,f'{method} {path}: expected {status}, got {code}: {data[:200].decode()}'
    return json.loads(data) if data else None
def login(username,key=None,password=None):
    global token
    token='';token=call('/auth/login','POST',{'username':username,'password':password or env[key]})['token'];return token
def rows(resource):return call('/records/'+resource+'?size=100')['items']
def create(resource,data):
    row=call('/records/'+resource,'POST',data,201);fixtures.append((resource,row['id']));return row
def grant(uid,resource,id,write=False):return create('userentitypermission',dict(userrefid=uid,entitytype=0,entityid=id,userid=uid,deleted=0,resource=resource,readright=True,writeright=write))
try:
    call('/staff',status=401)
    for username,key in [('service.demo','CRM_SERVICE_DEMO_PASSWORD'),('marketing.demo','CRM_MARKETING_DEMO_PASSWORD'),('administrator.demo','CRM_ADMINISTRATOR_DEMO_PASSWORD')]:
        login(username,key);staff=call('/staff');assert len(staff)>=4 and all(set(s)=={'id','name','surname','roles'} for s in staff)
    checks.append('Staff directory authenticated and limited to safe names/roles for all three personas')
    login('marketing.demo','CRM_MARKETING_DEMO_PASSWORD');call('/interactions',status=403)
    d=call('/dashboard');assert not d['filters']['clients'];call('/dashboard?clientId=1',status=400)
    login('service.demo','CRM_SERVICE_DEMO_PASSWORD');d=call('/dashboard');clients=d['filters']['clients'];owners=d['filters']['owners'];assert clients and owners
    client_id=clients[0]['id'];filtered=call('/dashboard?clientId='+str(client_id));assert next(k['value'] for k in filtered['kpis'] if k['id']=='clients')==1
    call('/dashboard?ownerId='+str(owners[0]['id']));call('/dashboard?ownerId=2147483647',status=400);call('/dashboard?clientId=2147483647',status=400)
    checks.append('Dashboard client/owner filters scoped and invalid or unsupported filters rejected')
    queue=call('/interactions?size=100');assert queue['items'] and queue['canCreate'];assert queue['summary']['total']==queue['total']
    for s in [0,1,2,4,5]:assert all(r['status']==s for r in call('/interactions?status='+str(s))['items'])
    assert all(r['client_id']==client_id for r in call('/interactions?clientId='+str(client_id))['items'])
    assert not call('/interactions?q=%25')['items']
    call('/interactions?page=-1',status=400);call('/interactions?size=101',status=400);call('/interactions?from=2026-12-31&to=2026-01-01',status=400)
    checks.append('Interaction queue search, status/client filters, counts and pagination validated')
    admin=login('admin','CRM_ADMIN_PASSWORD');template=rows('interactionservices')[0]
    excluded={'id','version','createddate','modifieddate','isactive','usercreated','usermodified'}
    data={k:v for k,v in template.items() if k not in excluded};data.update(userdescription='Workflow verification '+str(int(time.time())),status=0)
    interaction=create('interactionservices',data);iid=interaction['id'];other=next(i for i in rows('interactionservices') if i['id']!=iid)
    type_id=call('/lookups/interactionservicetypes?source=interactionlogs')[0]['id']
    login('service.demo','CRM_SERVICE_DEMO_PASSWORD');actor=int(call('/me')['id'])
    detail=call('/interactions/'+str(iid));assert detail['canWrite'] and detail['canLog'] and detail['canReadLogs']
    draft={'note':'Verified customer follow-up and recorded the next service action.','hours':0.75,'typeId':type_id,'status':1,'userid':1,'contactid':1,'interactionid':other['id']}
    log=call(f'/interactions/{iid}/logs','POST',draft,201);fixtures.append(('interactionlogs',log['id']))
    assert log['userid']==actor and log['interactionid']==iid and log['contactid']==interaction['clientcontactid']
    for patch in [{'note':' '},{'hours':-1},{'hours':25},{'typeId':2147483647},{'status':5}]:
        call(f'/interactions/{iid}/logs','POST',{**draft,**patch},400)
    timeline=call(f'/interactions/{iid}/logs');assert timeline['total']==1 and timeline['hours']==0.75 and timeline['items'][0]['id']==log['id']
    detail=call('/interactions/'+str(iid));assert detail['context']['log_count']==1 and detail['context']['logged_hours']==0.75
    changed=call(f'/interactions/{iid}/status','PUT',{'status':2,'version':detail['interaction']['version']});assert changed['status']==2
    call(f'/interactions/{iid}/status','PUT',{'status':0,'version':detail['interaction']['version']},409)
    call(f'/interactions/{iid}/status','PUT',{'status':3,'version':changed['version']},400)
    checks.append('Work note linked to current parent/actor, timeline totals, input validation and optimistic status updates')
    call('/records/interactionlogs/'+str(log['id']),'PUT',{'version':log['version'],'interactionid':other['id']},400)
    update=call('/records/interactionlogs/'+str(log['id']),'PUT',{'version':log['version'],'userid':1,'note':'Verified customer follow-up and next service action.'});assert update['userid']==actor
    checks.append('Generic log updates preserve the original author and cannot change interaction')
    token=admin;role=next(r for r in rows('roles') if r['name']=='CRM_SERVICE');password=secrets.token_urlsafe(18)
    user=create('users',dict(name='Workspace',surname='Verification',username='workspace-check-'+str(int(time.time())),password=password,address='Demo',phone='000',mobile='000',type='CRM_SERVICE',userid=0,deleted=0));uid=user['id']
    call(f'/users/{uid}/roles','PUT',[role['id']]);grant(uid,'interactionservices',iid);grant(uid,'clients',client_id)
    # A log grant for a different parent must not reveal that parent's timeline.
    hidden_log=create('interactionlogs',dict(interactionid=other['id'],userid=1,note='Restricted parent note',interactionstatus=0,timeperiod=3.0,interactiontype=type_id,contactid=other['clientcontactid'],type=type_id))
    grant(uid,'interactionlogs',hidden_log['id'])
    login(user['username'],password=password);queue=call('/interactions');assert [r['id'] for r in queue['items']]==[iid]
    assert queue['items'][0]['log_count']==0 and queue['items'][0]['logged_hours']==0
    assert call(f'/interactions/{iid}/logs')['total']==0 and not call('/records/interactionlogs')['items']
    call('/interactions/'+str(other['id']),status=403);call(f"/interactions/{other['id']}/logs",status=403)
    call('/records/interactionlogs/'+str(hidden_log['id']),status=403)
    call('/records/interactionlogs','POST',dict(interactionid=other['id'],note='Denied',interactiontype=type_id,type=type_id,timeperiod=1,interactionstatus=0),403)
    call(f'/interactions/{iid}/status','PUT',{'status':0,'version':changed['version']},403)
    assert not call('/interactions/'+str(iid))['canWrite']
    assert [c['id'] for c in call('/dashboard')['filters']['clients']]==[client_id]
    checks.append('Interaction and log record grants enforced in timelines, aggregates, generic access and status writes')
    token=admin;right=create('userrights',dict(name='interactionlogs',description='Workspace log visibility verification',roleid=role['id']))
    create('userpermission',dict(userrefid=uid,rightrefid=right['id'],readright=False,writeright=False,executeright=False,deleted=0))
    login(user['username'],password=password);detail=call('/interactions/'+str(iid));assert not detail['canReadLogs'] and not detail['canLog'] and detail['context']['log_count']==0
    call(f'/interactions/{iid}/logs',status=403)
    checks.append('Explicit log module denial hides composer, timeline and aggregates immediately')
finally:
    login('admin','CRM_ADMIN_PASSWORD')
    for resource,id in reversed(fixtures):call('/records/'+resource+'/'+str(id),'DELETE',status=204)
result={'passed':len(checks),'failed':0,'target':'Live Docker PostgreSQL + stateless backend + Angular gateway','checks':checks,'fixtureCleanup':'deactivated'}
(root/'experience-verification.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))
