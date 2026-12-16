"""Produce an additive, versioned migration with meaningful lookup values."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
statements=['-- Reference data only. No fictional customers or credentials.']
def insert(table,key,values):
    def literal(v):return str(v) if isinstance(v,(int,float)) else "'"+v.replace("'","''")+"'"
    cols=','.join(values)
    vals=','.join(literal(v) for v in values.values())
    statements.append(f'INSERT INTO {table} ({cols}) SELECT {vals} WHERE NOT EXISTS (SELECT 1 FROM {table} WHERE {key}={literal(values[key])});')
for code,label in [('AL','Albania'),('HU','Hungary'),('XK','Kosovo')]:insert('states','code',dict(code=code,description=label))
for city,code in [('Tirana','AL'),('Durres','AL'),('Budapest','HU'),('Pristina','XK')]:
    statements.append(f"INSERT INTO cities(description,stateid) SELECT '{city}',id FROM states WHERE code='{code}' AND NOT EXISTS(SELECT 1 FROM cities WHERE description='{city}');")
for code,label,default in [('EUR','Euro',1),('ALL','Albanian lek',0),('HUF','Hungarian forint',0),('USD','US dollar',0)]:insert('currency','code',dict(code=code,description=label,userid=1,isdefault=default,deleted=0))
for table,key,labels in [
    ('priorities','priorityname',['Low','Normal','High','Urgent']),
    ('bussinesstypes','bussinesstype',['Technology services','Retail and distribution','Manufacturing','Professional services']),
    ('aims','aimdescription',['Technical support','Account review','Product demonstration','Contract renewal']),
    ('claims','claimdescription',['Technical incident','Billing inquiry','Service request','Product question']),
    ('contracttypes','description',['Annual support','Software subscription','Professional services']),
    ('interactioncategories','description',['Customer support','Sales meeting','Account management']),
    ('interactionservicetypes','description',['Phone call','Email','On-site visit','Video meeting']),
    ('potentialcontactcategories','description',['Decision maker','Technical evaluator','Procurement']),
    ('eventcategories','description',['Discovery call','Product demonstration','Follow-up']),
    ('referenca','description',['Website inquiry','Customer referral','Industry event']),
]:
    for label in labels:insert(table,key,{key:label})
target=root/'backend/src/main/resources/db/migration/V2__reference_data.sql'
target.write_text('\n\n'.join(statements)+'\n')
print('Generated reference migration; no customer records included')
