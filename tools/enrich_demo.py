"""Meaningful, idempotent report fixtures. Operates only on labeled demo clients."""
from pathlib import Path
import runpy,json,urllib.request,datetime
n=runpy.run_path(str(Path(__file__).with_name('seed_demo.py')))
req,ensure,lookup,rows=(n[k] for k in ['req','ensure','lookup','rows'])
def update(resource,row,changes):
    body={'version':row['version'],**changes}
    r=urllib.request.Request(n['base']+'/api/records/'+resource+'/'+str(row['id']),data=json.dumps(body).encode(),headers={'Authorization':'Bearer '+n['token'],'Content-Type':'application/json'},method='PUT')
    with urllib.request.urlopen(r,timeout=30) as response:return json.load(response)
clients=[r for r in rows('all','clients') if 'Demo' in r['clientname']]
year=datetime.date.today().year
for index,client in enumerate(clients):
    ensure('all','company','nipt',dict(nipt=client['nipt'],name=client['clientname'],status='Active',representative=client['administrator'],region='Tirana'))
    contact=next((c for c in rows('all','contactclients') if c['clientid']==client['id']),None)
    if contact is None:continue
    for month in [2,5,8,11]:
        description=f"Service review {year}-{month:02} — {client['clientname']}"
        service=ensure('all','interactionservices','userdescription',dict(clientcontactid=contact['id'],place=index%3,datestarted=f'{year}-{month:02}-12T10:00:00',datefinished=f'{year}-{month:02}-12T11:30:00',aimid=n['aim'],userdescription=description,status=1,priority=n['priority'] if month<8 else n['urgent'],contract=month!=2,price=150+index*25,othercost=index*10,currency=n['currency'],exchangerate=1,period=1.5,categoryid=n['category']))
        ensure('all','interactionlogs','note',dict(interactionid=service['id'],userid=n['admin'],note=f"Reviewed service availability and agreed next steps for {client['clientname']} ({year}-{month:02}).",interactionstatus=1,timeperiod=1.5,interactiontype=n['logtype'],contactid=contact['id'],type=n['logtype']))
    update('clients',client,{'attributes':{**client.get('attributes',{}),'support_tier':'Premium' if index==0 else 'Standard'}})
template=clients[0];catalog=req('all','/catalog');fields=next(r['columns'] for r in catalog if r['name']=='clients')
new={f['name']:template.get(f['name']) for f in fields if not f['managed']}
new.update(clientname='Shkodra Retail — Demo',nipt='DEMO-SHKODRA-RETAIL',administrator='Drita Hoxha',email='office@shkodra-retail.example',website='https://shkodra-retail.example',otherinformation='Fictional new account awaiting a discovery call and contract proposal.',clientsincedate=f'{year}-11-01T09:00:00',bussinesstype=lookup('all','bussinesstypes','bussinesstype','Retail and distribution'),priority=n['urgent'])
ensure('all','clients','clientname',new)
ensure('all','dynamicfield','fieldkey',dict(fieldkey='support_tier',label='Support tier',length=20,required=False,type='choice',entitytype='clients',attributes={'Standard':'Standard support','Premium':'Premium support'}))
print('Demo data enriched: 4 fictional clients, company records, 12 historical reviews with notes, and a typed Support tier field.')
