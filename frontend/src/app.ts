import { Component, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Icon } from './icon';
import { AssistantPage } from './assistant';
import { Modal } from './modal';
import { Interactions } from './interactions';
import { Staff } from './staff';
import { DashboardPage } from './dashboard';
import { Reports } from './reports';
import { Schedule, Profile } from './workspace';
import { legacyOptions } from './legacy-options';
import { LocaleService, TranslatePipe } from './i18n';
export const session={token:''};
interface Field {name:string;type:string;required:boolean;managed:boolean;reference?:string;[key:string]:any;}
interface Resource {name:string;label:string;domain:string;readonly:boolean;columns:Field[];}
interface Page {items:Row[];total:number;totalPages:number;page:number;size:number;hasNext:boolean;hasPrevious:boolean;sort:string;direction:string;}
type Row=Record<string,any>;
@Component({selector:'crm-app',standalone:true,imports:[CommonModule,FormsModule,Reports,Schedule,Profile,DashboardPage,Icon,Interactions,Staff,Modal,AssistantPage,TranslatePipe],templateUrl:'./app.html'})
export class App {
  constructor(){this.setLanguage(localStorage.getItem('crm-locale')||'en');window.addEventListener('hashchange',()=>{if(this.signedIn){const pieces=location.hash.split('/');const view=pieces[1];if(view==='assistant'){if(this.canAskAssistant){this.assistantOpened=true;this.view=view;}else{this.dashboard();}return;}if(['reports','calendar','tasks','profile','records','dashboard','interactions','staff'].includes(view)){this.view=view;if(view==='interactions')this.interactionId=Number(pieces[2])||undefined;}}});}
  http=inject(HttpClient);locale=inject(LocaleService); username='admin';password='';signedIn=false;busy=false;error='';notice='';user='';
  domains=['clients','contracts','service','identity'];catalog:Resource[]=[];selected?:Resource;
  rows:Row[]=[];total=0;page=0;q='';active=true;sort='id';direction='desc';filterField='';filterValue='';editing?:Row;viewing?:Row;viewingResource?:Resource;relatedRows:Record<string,Row[]>={};relatedTotals:Record<string,number>={};relatedErrors:Record<string,string>={};relatedBusy=false;relationText:Record<string,string>={};stats:Row={};view='dashboard';reports:string[]=[];report='';reportRows:Row[]=[];lookups:Record<string,Row[]>={};lookupLoadedAt:Record<string,number>={};lookupRequests=new Map<string,Promise<Row[]>>();recordPageCache=new Map<string,{page:Page;loadedAt:number}>();
  roles:Row[]=[];userRoles:number[]=[];attributes='{}';customFields:Row[]=[];
  async request<T>(method:string,path:string,body?:any):Promise<T>{return firstValueFrom(this.http.request<T>(method,path,{body}));}
  url(r:Resource){return `/api/records/${r.name}`;}
  fail(e:any){this.error=e instanceof HttpErrorResponse?(e.error?.message||`Request failed (${e.status})`):String(e.message||e);if(e.status===401)this.logout();}
  get canAskAssistant(){return this.catalog.some(r=>r.name==='clients');}
  assistantOpened=false;
  async login(){const requestedAssistant=location.hash==='#/assistant';this.error='';this.busy=true;try{const result=await this.request<any>('POST','/api/auth/login',{username:this.username,password:this.password});session.token=result.token;this.userRolesNames=result.roles;this.user=result.username;this.password='';this.signedIn=true;this.catalog=await this.request<Resource[]>('GET','/api/catalog');await this.preloadConfigurationLookups();Interactions.clearCache();if(requestedAssistant&&this.canAskAssistant)this.show('assistant');else await this.dashboard();this.preferences(await this.request<Row>('GET','/api/profile'));if(location.hash.startsWith('#/reports'))this.view='reports';}catch(e){this.fail(e);}finally{this.busy=false;}}
  logout(){this.assistantOpened=false;this.view='dashboard';this.accountOpen=false;session.token='';this.signedIn=false;this.catalog=[];this.rows=[];this.editing=undefined;this.stats={};this.lookups={};this.lookupLoadedAt={};this.lookupRequests.clear();this.recordPageCache.clear();Interactions.clearCache();this.reportRows=[];this.password='';}
  async dashboard(){this.mobileNav=false;this.accountOpen=false;this.view='dashboard';this.editing=undefined;this.error='';this.notice='';location.hash='/dashboard';window.scrollTo(0,0);}
  resources(domain:string){return this.catalog.filter(r=>r.domain===domain&&r.name!=='interactionlogs');}
  async select(r:Resource){this.mobileNav=false;this.accountOpen=false;window.scrollTo(0,0);if(['interactionservices','interactionlogs'].includes(r.name)){this.selected=this.catalog.find(x=>x.name==='interactionservices');this.interactionId=undefined;this.show('interactions');return;}this.selected=r;this.view='records';this.page=0;this.q='';this.active=true;this.sort='id';this.direction='desc';this.filterField=this.filterValue='';this.editing=undefined;await this.load();}
  async load(){if(!this.selected)return;this.busy=true;this.error='';try{await this.loadReferenceLookups(this.selected);const key=`${this.selected.name}|${this.page}|${this.active}|${this.q}|${this.sort}|${this.direction}|${this.filterField}|${this.filterValue}`;const ttl=['requests'].includes(this.selected.name)?15_000:300_000;const cached=this.recordPageCache.get(key);if(cached&&Date.now()-cached.loadedAt<ttl){this.rows=cached.page.items;this.total=cached.page.total;return;}const params=new URLSearchParams({page:String(this.page),size:'25',q:this.q,active:String(this.active),sort:this.sort,direction:this.direction});if(this.filterField&&this.filterValue!==''){const textSearch=this.filterDefinition&&!this.isReferenceField(this.filterDefinition)&&!this.options(this.filterDefinition).length&&['text','textarea'].includes(this.fieldKind(this.filterDefinition));params.set(`${textSearch?'contains':'filter'}.${this.filterField}`,this.filterValue);}const result=await this.request<Page>('GET',`${this.url(this.selected)}?${params}`);this.rows=result.items;this.total=result.total;this.recordPageCache.set(key,{page:result,loadedAt:Date.now()});}catch(e){this.fail(e);}finally{this.busy=false;}}
  get filterableFields(){return this.selected?.columns.filter(f=>!['userpass','attributes','version','createddate','modifieddate','usercreated','usermodified'].includes(f.name)&&(!/id$/i.test(f.name)||!!this.referenceFor(f))).slice(0,40)||[];}
  get filterDefinition(){return this.filterableFields.find(f=>f.name===this.filterField);}
  get totalPages(){return Math.max(1,Math.ceil(this.total/25));}
  async sortBy(name:string){if(this.sort===name)this.direction=this.direction==='asc'?'desc':'asc';else{this.sort=name;this.direction='asc';}this.page=0;await this.load();}
  async applyFieldFilter(){this.page=0;await this.load();}
  async clearFieldFilter(){this.filterField=this.filterValue='';this.page=0;await this.load();}
  get columns(){return this.selected?.columns.filter(c=>!['id','userpass','attributes','createddate','modifieddate','usercreated','usermodified','version'].includes(c.name)&&(!/id$/i.test(c.name)||!!this.referenceFor(c))).slice(0,7)||[];}
  get fields(){return this.selected?.columns.filter(c=>!c.managed)||[];}
  formSections(){
    const resource=this.selected?.name||'';
    const sections:Record<string,Array<[string,string[]]>>={
      clients:[['Client profile',['clientname','legalstatus','administrator','bussinesstype','priority','nipt','numberofemployee','clientsincedate','status','useridassistent']],['Contact information',['phone','mobilephone','email','fax','address','website','city']],['Additional information',['otherinformation','isactive']]],
      contactclients:[['Client relationship',['clientid','name','surname','position','departament']],['Contact information',['email','officenumber','mobilephone','fax','officeaddress']],['Notes',['information']]],
      contracts:[['Contract details',['clientid','type','status','contractvalue','currency','exchangerate']],['Term dates',['datestarted','datefinished','contractdate']],['Signing parties',['clientsign','companysign']],['Contract notes',['information']]],
      interactionservices:[['Client and service',['clientcontactid','aimid','place','categoryid']],['Schedule and status',['datestarted','datefinished','period','status','priority']],['Cost and coverage',['contract','price','othercost','currency','exchangerate']],['Description',['userdescription']]],
      requests:[['Request details',['clientcontactid','claimid','status','priority','description']]],
      potentialclients:[['Prospect profile',['name','priority','status']],['Contact information',['phone','mobilephone','email','address']],['Notes',['information']]],
      potentialcontacts:[['Prospect relationship',['potentialclient','name','surname','category','referenca']],['Contact information',['phone','mobilephone','email','address','userassign','priority','status']],['Notes',['information']]],
      events:[['Activity',['contactid','contactway','contactdate','category']],['Follow-up',['recontact','recontactdate','recontactway']],['Notes',['information']]],
      interactionlogs:[['Work log',['interactionid','userid','note','interactionstatus','timeperiod','interactiontype','type','contactid']]]
    };
    const hidden:Record<string,string[]>={contactclients:['isactive'],contracts:['isactive'],interactionservices:['isactive'],interactionlogs:['isactive'],requests:['isactive'],potentialclients:['isactive'],potentialcontacts:['isactive'],events:['isactive']};
    const available=this.fields.filter(f=>!hidden[resource]?.includes(f.name)&&!(resource==='events'&&['recontactdate','recontactway'].includes(f.name)&&this.editing?.['recontact']!==true));
    const groups=(sections[resource]||[['General information',available.map(f=>f.name)]]).map(([title,names])=>({title,fields:names.map(name=>available.find(f=>f.name===name)).filter((f):f is Field=>!!f)})).filter(group=>group.fields.length);
    const included=new Set(groups.flatMap(group=>group.fields.map(f=>f.name)));const remaining=available.filter(f=>!included.has(f.name));if(remaining.length)groups.push({title:'Additional fields',fields:remaining});return groups;
  }
  fieldKind(field:Row|Field){const raw=String(field['type']||'').trim(),upper=raw.toUpperCase();const legacy:Row={TEXT:'text',SECRET:'password',TEXTAREA:'textarea',RADIO:'radio',SELECTONE:'select',CHECKONE:'checkbox',NUMBER:'number',DOUBLE:'number',MASK:'mask',DATE:'date',DATETIME:'datetime-local'};if(legacy[upper])return legacy[upper];const type=raw.toLowerCase();if(type==='boolean'||type==='bool')return 'checkbox';if(type==='date')return 'date';if(type.includes('timestamp')||type.includes('datetime'))return 'datetime-local';if(/int|double|decimal|numeric|real/.test(type))return 'number';if(type==='text')return 'textarea';return 'text';}
  inputType(f:Field|Row){const kind=this.fieldKind(f);return kind==='datetime-local'?'datetime-local':kind==='date'?'date':kind==='number'?'number':kind==='checkbox'?'checkbox':kind==='password'?'password':'text';}
  formDateValue(field:Field|Row,value:any){if(value==null||value==='')return value;const kind=this.fieldKind(field);if(kind==='date')return String(value).slice(0,10);if(kind==='datetime-local')return String(value).replace(/Z$/,'').slice(0,16);return value;}
  isReferenceField(field:Field){const reference=this.referenceFor(field);return !!reference&&Object.prototype.hasOwnProperty.call(this.lookups,reference);}
  referenceOptions(field:Field){const reference=this.referenceFor(field);const options=reference?this.lookups[reference]||[]:[];if(reference==='contactclients'&&this.selected?.name==='contracts'&&this.editing?.['clientid'])return options.filter(o=>String(o['clientid'])===String(this.editing?.['clientid']));return options;}
  suggestedReference(field:Field){return ['clients','contactclients','potentialclients','potentialcontacts','users','bussinesstypes','cities','aims','interactioncategories'].includes(this.referenceFor(field)||'');}
  referenceLabel(option:Row,reference:string){const base=this.display(option);if(reference==='clients')return [base,option['nipt']].filter(Boolean).join(' · ');if(reference==='contactclients')return [base,option['email'],option['mobilephone']||option['phone']].filter(Boolean).join(' · ');if(reference==='contracts')return [base,option['contractdate']?new Date(option['contractdate']).toLocaleDateString():null,option['contractvalue']].filter(Boolean).join(' · ');return [base,option['email']||option['phone']].filter(Boolean).join(' · ');}
  referenceInput(field:Field,label:string){const reference=this.referenceFor(field);if(!reference)return;this.relationText[field.name]=label;const match=this.referenceOptions(field).find(o=>this.referenceLabel(o,reference)===label);this.editing![field.name]=match?.['id']??null;this.fieldChanged(field);}
  get detailFields(){return this.viewingResource?.columns.filter(f=>!['id','userpass','attributes','createddate','modifieddate','usercreated','usermodified','version'].includes(f.name))||[];}
  detailCell(field:Field){const value=this.viewing?.[field.name];if(value==null||value==='')return '—';const ref=field.reference||this.referenceFor(field);if(!ref)return value;const match=(this.lookups[ref]||[]).find(item=>String(item['id'])===String(value));return match?this.display(match):value;}
  maskPattern(mask:any){return typeof mask==='string'&&mask?mask.replace(/[.*+?^${}()|[\]\\]/g,'\\$&').replace(/9/g,'\\d').replace(/a/gi,'[A-Za-z]').replace(/\*/g,'.'):null;}
  options(f:Field){const entity=this.selected?.name;const map:Row={clients:'clientstage',contracts:'contractstatus',requests:'requeststatus',events:'eventstatus',interactionservices:'interactionservicestatus',interactionlogs:'interactionstatus',potentialclients:'potentialclient',potentialcontacts:'potentialcontact'};const key=f.name==='place'?'place':['contactway','recontactway'].includes(f.name)?'contactway':f.name==='legalstatus'?'clientlegalstatus':f.name==='status'?map[entity||'']:f.name==='interactionstatus'?'interactionstatus':'';return legacyOptions[key]||[];}
  fieldChanged(f:Field){if(this.selected?.name==='interactionservices'&&['datestarted','datefinished'].includes(f.name)&&this.editing?.['datestarted']&&this.editing?.['datefinished'])this.editing['period']=(new Date(this.editing['datefinished']).getTime()-new Date(this.editing['datestarted']).getTime())/3600000;if(this.selected?.name==='contracts'&&f.name==='clientid'&&this.editing?.['clientsign']&&!this.referenceOptions({name:'clientsign'} as Field).some(o=>String(o['id'])===String(this.editing?.['clientsign']))){this.editing['clientsign']=null;this.relationText['clientsign']='';}if(this.selected?.name==='events'&&f.name==='recontact'&&this.editing?.['recontact']&&String(this.editing?.['recontactdate']).startsWith('1900-01-01'))this.editing['recontactdate']=this.editing['contactdate']||this.localDateTime();}
  localDateTime(date=new Date()){return `${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(date.getDate()).padStart(2,'0')}T${String(date.getHours()).padStart(2,'0')}:${String(date.getMinutes()).padStart(2,'0')}`;}
  label(name:string){const labels:Row={clientname:'Client name',legalstatus:'Legal status',bussinesstype:'Business type',mobilephone:'Mobile phone',useridassistent:'Account assistant',clientid:'Client',clientcontactid:'Client contact',clientsign:'Client signatory',companysign:'Company signer',datestarted:'Start date',datefinished:'Finish date',contractdate:'Contract date',clientsincedate:'Client since',isactive:'Active',nipt:'Tax ID (NIPT)',numberofemployee:'Employees',otherinformation:'Other information',contractvalue:'Contract value',exchangerate:'Exchange rate',aimid:'Aim',categoryid:'Category',claimid:'Claim',userassign:'Assigned user',userdescription:'Description',dateformat:'Date format',userrefid:'User',rightrefid:'Right',recontactdate:'Follow-up date',recontactway:'Follow-up channel',contactdate:'Contact date and time',contactway:'Contact channel',contactid:'Contact',departament:'Department',officeaddress:'Office address',officenumber:'Office phone'};return labels[name]||name.charAt(0).toUpperCase()+name.slice(1);}
  display(row:Row){return row['label']||row['clientname']||row['name']||row['description']||row['priorityname']||row['bussinesstype']||row['aimdescription']||row['code']||'Unnamed record';}
  async preloadConfigurationLookups(){try{const values=await this.request<Record<string,Row[]>>('GET','/api/lookups');const loadedAt=Date.now();for(const [resource,rows] of Object.entries(values)){this.lookups[resource]=rows;this.lookupLoadedAt[resource]=loadedAt;}}catch{this.lookups={};this.lookupLoadedAt={};}}
  invalidateEntity(resource:string){delete this.lookups[resource];delete this.lookupLoadedAt[resource];this.lookupRequests.delete(resource);for(const key of this.recordPageCache.keys())if(key.startsWith(resource+'|'))this.recordPageCache.delete(key);}
  referenceFor(field:Field):string|undefined{
    if(field.reference)return field.reference;
    const aliases:Row={clientid:'clients',clientsign:'contactclients',companysign:'users',clientcontactid:'contactclients',interactionid:'interactionservices',userid:'users',user_id:'users',userassign:'users',useridassistent:'users',userrefid:'users',usermodified:'users',usercreated:'users',aimid:'aims',priority:'priorities',currency:'currency',contract:'contracts',claimid:'claims',roleid:'roles',rightrefid:'userrights',stateid:'states',city:'cities',referenca:'referenca',potentialclient:'potentialclients'};
    if(field.name==='contactid')return this.selected?.name==='events'?'potentialcontacts':'contactclients';
    if(field.name==='categoryid')return this.selected?.name==='events'?'eventcategories':this.selected?.name==='potentialcontacts'?'potentialcontactcategories':'interactioncategories';
    return aliases[field.name];
  }
  async loadReferenceLookups(resource:Resource){
    const references=[...new Set(resource.columns.map(f=>this.referenceFor(f)).filter((v):v is string=>!!v))];
    await Promise.all(references.map(async reference=>{
      if(Object.prototype.hasOwnProperty.call(this.lookups,reference)&&Date.now()-(this.lookupLoadedAt[reference]||0)<300_000)return;
      if(this.lookupLoadedAt[reference]){delete this.lookups[reference];delete this.lookupLoadedAt[reference];}
      let pending=this.lookupRequests.get(reference);
      if(!pending){const path=`/api/lookups/${encodeURIComponent(reference)}`;pending=this.request<Row[]>('GET',path).catch(()=>this.request<Row[]>('GET',`${path}?source=${encodeURIComponent(resource.name)}`).catch(()=>[]));this.lookupRequests.set(reference,pending);}
      try{this.lookups[reference]=await pending;this.lookupLoadedAt[reference]=Date.now();}finally{this.lookupRequests.delete(reference);}
    }));
  }
  displayCell(field:Field,value:any){
    if(value==null||value==='')return 'â€”';
    const reference=this.referenceFor(field);if(!reference)return value;
    const match=(this.lookups[reference]||[]).find(item=>String(item['id'])===String(value));
    return match?this.display(match):'Unavailable';
  }
  async edit(row?:Row){if(!this.selected)return;this.error='';this.notice='';this.attributes=JSON.stringify(row?.['attributes']||{},null,2);this.editing=row?{...row}:{};if(row)for(const f of this.fields)this.editing[f.name]=this.formDateValue(f,this.editing[f.name]);if(!row)for(const f of this.fields){if(this.fieldKind(f)==='checkbox')this.editing[f.name]=f.name==='isactive';}
    if(!row&&this.selected.name==='events'){this.editing['contactdate']=this.localDateTime();this.editing['recontact']=false;this.editing['recontactdate']='1900-01-01T00:00';this.editing['recontactway']=0;}
    try{await this.loadReferenceLookups(this.selected);
      this.relationText={};for(const f of this.fields)if(this.suggestedReference(f)){const ref=this.referenceFor(f)!;const option=this.referenceOptions(f).find(o=>String(o['id'])===String(this.editing?.[f.name]));this.relationText[f.name]=option?this.referenceLabel(option,ref):'';}
      if(this.selected.name==='users'&&row){this.roles=(await this.request<Page>('GET','/api/records/roles?size=100')).items;this.userRoles=await this.request<number[]>('GET',`/api/users/${row['id']}/roles`);}
      this.customFields=await this.request<Row[]>('GET',`/api/dynamic-fields/${this.selected.name}`);this.customValues={...(row?.['attributes']||{})};for(const f of this.customFields)this.customValues[f['fieldkey']]=this.formDateValue(f,this.customValues[f['fieldkey']]);
    }catch(e){this.fail(e);}}
  toggleRole(id:number,checked:boolean){this.userRoles=checked?[...this.userRoles,id]:this.userRoles.filter(r=>r!==id);}
  async save(){if(!this.selected||!this.editing)return;this.busy=true;this.error='';try{const data={...this.editing};delete data['id'];delete data['createddate'];delete data['modifieddate'];delete data['usercreated'];delete data['usermodified'];data['attributes']={...JSON.parse(this.attributes),...this.customValues};for(const f of this.fields)if(data[f.name]==='')data[f.name]=null;const id=this.editing['id'];const result=await this.request<Row>(id?'PUT':'POST',this.url(this.selected)+(id?`/${id}`:''),data);if(this.selected.name==='users'&&id)await this.request('PUT',`/api/users/${result['id']}/roles`,this.userRoles);this.invalidateEntity(this.selected.name);this.editing=undefined;this.notice='Record saved';if(this.view==='interactions'){Interactions.clearCache();this.interactionRefresh++;return;}await this.load();}catch(e){this.fail(e);}finally{this.busy=false;}}
  async deactivate(row:Row){if(!this.selected||!confirm(`Deactivate ${this.display(row)}?`))return;try{await this.request('DELETE',`${this.url(this.selected)}/${row['id']}`);this.invalidateEntity(this.selected.name);this.notice='Record deactivated';await this.load();}catch(e){this.fail(e);}}
  async openDetail(row:Row,resource=this.selected){if(!resource)return;this.viewingResource=resource;this.viewing={...row};this.relatedRows={};this.relatedTotals={};this.relatedErrors={};this.relatedBusy=true;this.error='';try{await this.loadReferenceLookups(resource);const related=this.relatedResources(resource.name);await Promise.all(related.map(async name=>{const target=this.catalog.find(r=>r.name===name);if(!target)return;try{const query=new URLSearchParams({page:'0',size:'6',active:'true',...this.relatedFilter(resource.name,row)});const page=await this.request<Page>('GET',`${this.url(target)}?${query}`);this.relatedRows[name]=page.items;this.relatedTotals[name]=page.total;}catch(e:any){this.relatedErrors[name]=e.status===403?'You do not have access to these linked records.':e.status===404?'The linked records are unavailable.':'Could not load these linked records.';}}));}catch(e){this.fail(e);}finally{this.relatedBusy=false;}}
  relatedResources(name:string){if(name==='clients')return ['contactclients','contracts','interactionservices','requests'];if(name==='contactclients')return ['interactionservices','requests'];if(name==='interactionservices')return ['interactionlogs'];if(name==='potentialclients')return ['potentialcontacts'];if(name==='potentialcontacts')return ['events'];return [];}
  relatedFilter(name:string,row:Row):Record<string,string>{if(name==='clients')return {clientId:String(row['id'])};if(name==='contactclients')return {contactId:String(row['id'])};if(name==='interactionservices')return {interactionId:String(row['id'])};if(name==='potentialclients')return {potentialClientId:String(row['id'])};if(name==='potentialcontacts')return {potentialContactId:String(row['id'])};return {};}
  relatedLabel(name:string){return this.catalog.find(r=>r.name===name)?.label||name;}
  relatedText(row:Row){if(row['clientname'])return row['clientname'];if(row['name']||row['surname'])return `${row['name']||''} ${row['surname']||''}`.trim();return row['userdescription']||row['description']||row['information']||row['note']||row['label']||'Related record';}
  async openRelated(name:string,row:Row){const resource=this.catalog.find(r=>r.name===name);if(resource)await this.openDetail(row,resource);}
  async openReports(){this.view='reports';this.editing=undefined;this.error='';try{this.reports=await this.request<string[]>('GET','/api/reports');}catch(e){this.fail(e);}}
  async runReport(){try{this.reportRows=await this.request<Row[]>('GET',`/api/reports/${this.report}`);}catch(e){this.fail(e);}}
  async download(){try{const blob=await firstValueFrom(this.http.get(`/api/reports/${this.report}?format=csv`,{responseType:'blob'}));const url=URL.createObjectURL(blob);const a=document.createElement('a');a.href=url;a.download=this.report+'.csv';a.click();URL.revokeObjectURL(url);}catch(e){this.fail(e);}}
  keys(row:Row){return Object.keys(row);}

  language='en';userRolesNames:string[]=[];customValues:Row={};
  preferences(profile:Row){this.fullName=[profile['name'],profile['surname']].filter(Boolean).join(' ')||this.user;this.setLanguage(profile['language']||localStorage.getItem('crm-locale')||'en');document.documentElement.dataset['theme']=profile['theme']||'light';}
  setLanguage(language:string){this.language=language==='sq'?'sq':'en';this.locale.set(this.language);localStorage.setItem('crm-locale',this.language);}
  t(text:string){return this.locale.translate(text);}
  show(view:string){if(view==='assistant'){if(!this.canAskAssistant)return;this.assistantOpened=true;}this.accountOpen=false;this.mobileNav=false;this.view=view;this.editing=undefined;this.error='';location.hash='/'+view;window.scrollTo(0,0);}
  async openRecord(event:Row){if(event['resource']==='interactionservices'){this.interactionId=event['id'];this.view='interactions';this.editing=undefined;location.hash='/interactions/'+event['id'];return;}const r=this.catalog.find(x=>x.name===event['resource']);if(!r)return;await this.select(r);try{await this.edit(await this.request<Row>('GET',`${this.url(r)}/${event['id']}`));}catch(e){this.fail(e);}}
  choices(field:Row){const kind=this.fieldKind(field);if(!['select','radio'].includes(kind))return [];const attrs=field['attributes'];if(Array.isArray(attrs))return attrs.map((item:any,index:number)=>typeof item==='object'&&item!==null?{value:item['value']??item['key']??index,label:String(item['label']??item['name']??item['value']??index)}:{value:item,label:String(item)});return attrs&&typeof attrs==='object'?Object.entries(attrs).map(([value,label])=>({value,label:String(label)})):[];}
  async dashboardAction(event:Row){const r=this.catalog.find(x=>x.name===event['resource']);if(!r)return;if(event['id']){await this.openRecord(event);return;}await this.select(r);if(event['create'])await this.edit();}

  today=new Date();fullName='';accountOpen=false;mobileNav=false;interactionId?:number;interactionRefresh=0;
  dateTimer=window.setInterval(()=>this.today=new Date(),60000);
  ngOnDestroy(){clearInterval(this.dateTimer);}
  @HostListener('document:click',['$event']) outsideAccount(event:MouseEvent){if(!(event.target instanceof Element)||!event.target.closest('.account-area'))this.accountOpen=false;}
  @HostListener('document:keydown.escape') escapeAccount(){if(this.accountOpen){this.accountOpen=false;document.querySelector<HTMLButtonElement>('[data-account-toggle]')?.focus();}this.mobileNav=false;}
  toggleAccount(){this.accountOpen=!this.accountOpen;if(this.accountOpen)setTimeout(()=>document.querySelector<HTMLButtonElement>('.account-menu button')?.focus());}
  toggleNav(){this.mobileNav=!this.mobileNav;if(this.mobileNav)setTimeout(()=>document.querySelector('aside')?.scrollTo(0,0));}
  menuKey(event:KeyboardEvent){if(!['ArrowDown','ArrowUp','Home','End'].includes(event.key))return;event.preventDefault();const buttons=Array.from(document.querySelectorAll<HTMLButtonElement>('.account-menu button'));const current=buttons.indexOf(document.activeElement as HTMLButtonElement);const next=event.key==='Home'?0:event.key==='End'?buttons.length-1:(current+(event.key==='ArrowDown'?1:-1)+buttons.length)%buttons.length;buttons[next]?.focus();}
  navigationResources(domain:string){return domain==='identity'?this.catalog.filter(r=>['identity','reporting'].includes(r.domain)):this.resources(domain);}
  navigationLabel(domain:string){return ({clients:'Clients',contracts:'Contracts',service:'Services',identity:'Administration'} as Record<string,string>)[domain]||domain;}
  resourceIcon(name:string){if(['users','roles','userpermission','userentitypermission'].includes(name))return 'users';if(['company','clients','contactclients'].includes(name))return 'building';if(name.includes('contract'))return 'file';if(name.startsWith('potential')||['events','referenca'].includes(name))return 'megaphone';if(name.startsWith('interaction'))return 'service';if(name==='requests'||name==='claims')return 'message';if(name==='assigns')return 'task';return 'settings';}
  async workspaceEdit(event:Row){this.selected=this.catalog.find(r=>r.name==='interactionservices');if(!this.selected)return;this.view='interactions';if(event['create'])await this.edit();else try{await this.edit(await this.request<Row>('GET',`/api/records/interactionservices/${event['id']}`));}catch(e){this.fail(e);}}
}
