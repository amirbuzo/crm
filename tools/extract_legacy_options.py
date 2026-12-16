"""Retain the integer codes used by JSF instead of inventing new enums."""
from pathlib import Path
import xml.etree.ElementTree as ET
import json
root=Path(__file__).resolve().parents[1]
config=ET.parse(root/'crmbond/crm-web/src/main/webapp/WEB-INF/faces-config.xml')
for node in config.iter(): node.tag=node.tag.split('}')[-1]
labels={}
for line in (root/'crmbond/crm-web/src/main/resources/Bundle_en.properties').read_text(encoding='latin-1').splitlines():
    if '=' in line and not line.startswith('#'):
        k,v=line.split('=',1);labels[k.strip()]=v.strip()
options={}
for prop in config.iter('managed-property'):
    name=prop.findtext('property-name');entries=[]
    for entry in prop.findall('./map-entries/map-entry'):
        key=entry.findtext('key');value=entry.findtext('value') or ''
        if key is not None and key.isdigit():entries.append({'value':int(key),'label':labels.get(value,value.replace('_',' ').title())})
    if entries:options[name]=entries
(root/'frontend/src/legacy-options.ts').write_text('export const legacyOptions: Record<string,{value:number,label:string}[]> = '+json.dumps(options,indent=2)+';\n')
print('Extracted JSF options:',', '.join(options))
