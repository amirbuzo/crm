"""Add three meaningful demo workspaces without resetting existing passwords.
Passwords are generated once and retained only in the ignored local .env file.
"""
import json,os,secrets,urllib.request,datetime
from pathlib import Path
root=Path(__file__).resolve().parents[1];path=root/'.env'
env=os.environ.copy();text=path.read_text(encoding='utf-8')
for line in text.splitlines():
    if '=' in line:
        k,v=line.split('=',1);env.setdefault(k,v)
personas=[('service.demo','Arben','Service','CRM_SERVICE','CRM_SERVICE_DEMO_PASSWORD'),('marketing.demo','Elira','Marketing','MARKETING','CRM_MARKETING_DEMO_PASSWORD'),('administrator.demo','Mira','Administrator','ADMIN','CRM_ADMINISTRATOR_DEMO_PASSWORD')]
for username,first,last,role,key in personas:
    if not env.get(key):
        env[key]=secrets.token_urlsafe(18);text=text.rstrip()+'\n'+key+'='+env[key]+'\n'
path.write_text(text,encoding='utf-8')
base=env.get('CRM_GATEWAY_URL','http://127.0.0.1:8080');token=''
def api(route,method='GET',body=None):
    headers={'Content-Type':'application/json'}
    if token:headers['Authorization']='Bearer '+token
    request=urllib.request.Request(base+'/api'+route,data=None if body is None else json.dumps(body).encode(),headers=headers,method=method)
    with urllib.request.urlopen(request,timeout=30) as response:return json.load(response)
token=api('/auth/login','POST',{'username':'admin','password':env['CRM_ADMIN_PASSWORD']})['token']
def records(resource):
    page=0;result=[]
    while True:
        data=api(f'/records/{resource}?size=100&page={page}');result+=data['items'];page+=1
        if len(result)>=data['total']:return result
def ensure(resource,key,data):
    existing=next((row for row in records(resource) if row.get(key)==data[key]),None)
    return existing or api('/records/'+resource,'POST',data)
roles=records('roles');accounts={}
for username,first,last,role,key in personas:
    row=ensure('users','username',dict(name=first,surname=last,username=username,password=env[key],address='Demo workspace',phone='000',mobile='000',email=username+'@bond-crm.example',type=role,userid=0,deleted=0,language='en',theme='light',currency='EUR',dateformat='dd/MM/yyyy',attributes={'demo_persona':role}))
    required=next(r['id'] for r in roles if r['name']==role);current=api(f"/users/{row['id']}/roles")
    if required not in current:api(f"/users/{row['id']}/roles",'PUT',current+[required])
    accounts[role]=row
# Give service staff genuine work on existing demo interactions without changing records.
assignments=records('assigns')
for service in records('interactionservices'):
    if 'Demo' in service.get('userdescription','') and not any(a['interactionid']==service['id'] and a['userid']==accounts['CRM_SERVICE']['id'] for a in assignments):
        api('/records/assigns','POST',dict(interactionid=service['id'],userid=accounts['CRM_SERVICE']['id']))
# Add a varied marketing portfolio and both due and upcoming follow-ups.
priority=next(r['id'] for r in records('priorities') if r['priorityname']=='Normal')
category=next(r['id'] for r in records('potentialcontactcategories') if r['description']=='Decision maker')
reference=next(r['id'] for r in records('referenca') if r['description']=='Industry event')
event_category=next(r['id'] for r in records('eventcategories') if r['description']=='Follow-up')
today=datetime.date.today()
admin_token=token
marketing_token=api('/auth/login','POST',{'username':'marketing.demo','password':env['CRM_MARKETING_DEMO_PASSWORD']})['token']
for index,(company,first,last,status) in enumerate([('Ionian Hospitality — Demo','Sara','Kodra',1),('Vjosa Manufacturing — Demo','Blerim','Leka',2),('Dardania Distribution — Demo','Nora','Gashi',0)]):
    slug=company.split(' —')[0].lower().replace(' ','-')
    lead=ensure('potentialclients','name',dict(name=company,phone='+355 4 000 0000',mobilephone='+355 69 000 0000',priority=priority,address='Fictional demo business address',email='info@'+slug+'.example',information='Interested in customer support and account management services.',status=status))
    contact=ensure('potentialcontacts','email',dict(potentialclient=lead['id'],name=first,surname=last,phone='+355 4 000 0000',mobilephone='+355 69 000 0000',email=first.lower()+'@'+slug+'.example',priority=priority,address='Fictional demo business address',userassign=accounts['MARKETING']['id'],category=category,referenca=reference,information='Primary evaluator for the demo support proposal.',status=3 if status==2 else 0))
    due=today+datetime.timedelta(days=(-2 if index==0 else index+2))
    token=marketing_token
    ensure('events','information',dict(contactid=contact['id'],contactway=['Email','Video meeting','Phone'][index],contactdate=(today-datetime.timedelta(days=index+1)).isoformat()+'T10:00:00',category=event_category,information='Proposal follow-up — '+company,recontact=True,recontactdate=due.isoformat()+'T10:00:00',recontactway=0))
    token=admin_token
print('Demo accounts ready: service.demo (CRM_SERVICE), marketing.demo (MARKETING), administrator.demo (ADMIN).')
print('Passwords are stored in .env under CRM_SERVICE_DEMO_PASSWORD, CRM_MARKETING_DEMO_PASSWORD and CRM_ADMINISTRATOR_DEMO_PASSWORD.')
