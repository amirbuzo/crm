"""Idempotent, explicitly invoked demo dataset; all companies are fictional.
Reference data is installed by Flyway in every environment. Run this script only
when demo business records are wanted. Reads local .env without printing secrets.
"""
import json,os,urllib.request
from pathlib import Path
root=Path(__file__).resolve().parents[1]
env=os.environ.copy()
if (root/'.env').exists():
    for line in (root/'.env').read_text().splitlines():
        if '=' in line:
            k,v=line.split('=',1);env.setdefault(k,v)
base=env.get('CRM_GATEWAY_URL','http://127.0.0.1:8080');token=''
def req(domain,path,body=None):
    headers={'Content-Type':'application/json'}
    if token:headers['Authorization']='Bearer '+token
    with urllib.request.urlopen(urllib.request.Request(base+'/api'+path,data=None if body is None else json.dumps(body).encode(),headers=headers,method='GET' if body is None else 'POST'),timeout=30) as r:return json.load(r)
token=req('identity','/auth/login',{'username':'admin','password':env['CRM_ADMIN_PASSWORD']})['token']
def rows(domain,name):return req(domain,'/records/'+name+'?size=100')['items']
def lookup(domain,name,field,value):return next(r['id'] for r in rows(domain,name) if r[field]==value)
def ensure(domain,name,key,data):
    existing=next((r for r in rows(domain,name) if r.get(key)==data[key]),None)
    return existing or req(domain,'/records/'+name,data)
admin=next(r['id'] for r in rows('identity','users') if r['username']=='admin')
priority=lookup('service','priorities','priorityname','Normal');urgent=lookup('service','priorities','priorityname','High')
currency=lookup('identity','currency','code','EUR');city=lookup('identity','cities','description','Tirana')
business=lookup('identity','bussinesstypes','bussinesstype','Technology services')
contract_type=lookup('contracts','contracttypes','description','Annual support')
aim=lookup('service','aims','aimdescription','Account review');category=lookup('service','interactioncategories','description','Account management')
claim=lookup('service','claims','claimdescription','Technical incident');logtype=lookup('service','interactionservicetypes','description','Video meeting')
for name,contact,surname,email,value,information in [
    ('Adriatic Digital — Demo','Arta','Dema','arta@adriatic-digital.example',12000,'Annual support for a fictional regional software company.'),
    ('Balkan Office Supply — Demo','Ilir','Kola','ilir@balkan-office.example',8400,'Customer onboarding and service planning for a fictional distributor.'),
    ('Danube Consulting — Demo','Mira','Nagy','mira@danube-consulting.example',18000,'Quarterly account reviews for a fictional consulting firm.'),
]:
    slug=name.split(' —')[0].lower().replace(' ','-')
    client=ensure('clients','clients','clientname',dict(clientname=name,legalstatus='Limited company',bussinesstype=business,phone='+355 4 000 0000',mobilephone='+355 69 000 0000',administrator=contact+' '+surname,nipt='DEMO-'+slug[:20],otherinformation=information,priority=priority,clientsincedate='2026-01-15T09:00:00',fax='N/A',address='Demo business address, Tirana',email=email,website='https://'+slug+'.example',city=city,numberofemployee=25,status=0,useridassistent=admin))
    person=ensure('clients','contactclients','email',dict(clientid=client['id'],name=contact,surname=surname,position='Operations Manager',departament='Operations',email=email,officeaddress='Demo business address, Tirana',information='Primary contact for account reviews and service requests.',officenumber='+355 4 000 0000',mobilephone='+355 69 000 0000',fax='N/A'))
    contract=ensure('contracts','contracts','information',dict(clientid=client['id'],type=contract_type,datestarted='2026-01-01T00:00:00',datefinished='2027-01-01T00:00:00',status=0,contractvalue=value,currency=currency,exchangerate=1,information=information,contractdate='2025-12-15T09:00:00',clientsign=person['id'],companysign=admin))
    interaction=ensure('service','interactionservices','userdescription',dict(clientcontactid=person['id'],place=0,datestarted='2026-12-16T10:00:00',datefinished='2026-12-16T11:00:00',aimid=aim,userdescription='Quarterly service review — '+name,status=0,priority=priority,contract=True,price=100,othercost=0,currency=currency,exchangerate=1,period=1,categoryid=category))
    ensure('service','assigns','interactionid',dict(interactionid=interaction['id'],userid=admin))
    ensure('service','requests','description',dict(clientcontactid=person['id'],userid=admin,claimid=claim,status=0,priority=urgent,description='Review intermittent VPN connectivity — '+name))
    ensure('service','interactionlogs','note',dict(interactionid=interaction['id'],userid=admin,note='Agenda confirmed with '+contact+'; review service availability and renewal options.',interactionstatus=0,timeperiod=0.25,interactiontype=logtype,contactid=person['id'],type=logtype))
prospect=ensure('marketing','potentialclients','name',dict(name='Alpine Logistics — Demo',phone='+355 4 000 0000',mobilephone='+355 69 000 0000',priority=priority,address='Fictional demo location, Tirana',email='procurement@alpine-logistics.example',information='Interested in service desk support for three distribution centers.',status=0))
potential=ensure('marketing','potentialcontacts','email',dict(potentialclient=prospect['id'],name='Elira',surname='Beka',phone='+355 4 000 0000',mobilephone='+355 69 000 0000',email='elira@alpine-logistics.example',priority=priority,address='Fictional demo location, Tirana',userassign=admin,category=lookup('marketing','potentialcontactcategories','description','Decision maker'),referenca=lookup('marketing','referenca','description','Website inquiry'),information='Operations lead evaluating annual support options.',status=0))
ensure('marketing','events','information',dict(contactid=potential['id'],contactway='Video meeting',contactdate='2026-12-17T14:00:00',category=lookup('marketing','eventcategories','description','Discovery call'),information='Discuss service desk scope and prepare a support proposal for Alpine Logistics — Demo.',recontact=True,recontactdate='2026-12-21T10:00:00',recontactway=0))
print('Meaningful demo dataset ready: 3 clients, linked contacts/contracts/service activity and 1 prospect. All fictional companies are labeled Demo.')
