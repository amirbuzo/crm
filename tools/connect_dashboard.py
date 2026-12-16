from pathlib import Path
import json,re
root=Path(__file__).resolve().parents[1]
p=root/'frontend/src/app.ts';s=p.read_text(encoding='utf-8')
s=s.replace("import { Reports }", "import { DashboardPage } from './dashboard';\nimport { Reports }")
s=s.replace('imports:[CommonModule,FormsModule,Reports,Schedule,Profile]','imports:[CommonModule,FormsModule,Reports,Schedule,Profile,DashboardPage]')
s=re.sub(r"  async dashboard\(\).*?\n  resources\(","  async dashboard(){this.view='dashboard';this.editing=undefined;this.error='';this.notice='';location.hash='/dashboard';}\n  resources(",s,count=1)
s=s.rsplit('}',1)[0]+'''  async dashboardAction(event:Row){const r=this.catalog.find(x=>x.name===event['resource']);if(!r)return;if(event['id']){await this.openRecord(event);return;}await this.select(r);if(event['create'])await this.edit();}
}\n'''
p.write_text(s,encoding='utf-8')
p=root/'frontend/src/app.html';s=p.read_text(encoding='utf-8');a=s.index("@if(view==='dashboard')");b=s.index("@if(view==='records'",a);s=s[:a]+"@if(view==='dashboard'){<crm-dashboard (openResource)=\"dashboardAction($event)\"/>}\n"+s[b:]
# Put personal workspace navigation before long administration/resource lists.
a=s.index("@if(userRolesNames.includes('ADMIN'))");b=s.index('<div class="sidebar-footer">',a);navigation=s[a:b];s=s[:a]+s[b:];position=s.index('@for(domain of domains;');s=s[:position]+navigation+'\n'+s[position:];p.write_text(s,encoding='utf-8')
p=root/'frontend/angular.json';d=json.loads(p.read_text());styles=d['projects']['crm']['architect']['build']['options']['styles'];
if 'src/dashboard.css' not in styles:styles.append('src/dashboard.css')
p.write_text(json.dumps(d,indent=2))
print('Connected role-aware dashboard and workspace navigation')
