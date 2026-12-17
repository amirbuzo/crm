import {Component,inject,OnInit,OnDestroy,Output,EventEmitter,signal,computed,ChangeDetectionStrategy} from '@angular/core';
import {CommonModule} from '@angular/common';
import {FormsModule} from '@angular/forms';
import {HttpClient} from '@angular/common/http';
import {firstValueFrom} from 'rxjs';
import {Icon} from './icon';
import {DashboardPanels} from './dashboard-panels';
import {Dashboard,Card,OptionPage,Row,number,format} from './dashboard-model';
import {TranslatePipe} from './i18n';

@Component({selector:'crm-dashboard',standalone:true,imports:[CommonModule,FormsModule,Icon,DashboardPanels,TranslatePipe],templateUrl:'./dashboard.html',changeDetection:ChangeDetectionStrategy.OnPush})
export class DashboardPage implements OnInit,OnDestroy {
  private http=inject(HttpClient);@Output()openResource=new EventEmitter<Row>();
  readonly data=signal<Dashboard|undefined>(undefined);readonly busy=signal(false);readonly error=signal('');
  readonly clientSearch=signal('');readonly ownerSearch=signal('');readonly clientOptions=signal<Row[]>([]);readonly ownerOptions=signal<Row[]>([]);
  readonly filters=signal({days:90,clientId:'',ownerId:''});readonly selectedKpis=signal<string[]>([]);readonly hiddenPanels=signal<string[]>([]);readonly newSearch=signal('');
  private request=0;private preferencesUser='';private optionTimers:Record<string,ReturnType<typeof setTimeout>|undefined>={};private optionVersions:Record<string,number>={client:0,owner:0};readonly primary=['clients','contracts','open_requests','open_services'];
  readonly orderedKpis=computed(()=>[...(this.data()?.kpis||[])].sort((a,b)=>this.rank(a.id)-this.rank(b.id)));
  readonly cards=computed(()=>this.orderedKpis().filter(card=>this.selectedKpis().includes(card.id)));
  readonly followups=computed(()=>this.data()?.widgets.find(w=>w.id==='marketing_followups'));
  readonly overdue=computed(()=>this.followups()?.rows.filter(row=>new Date(row['due']).getTime()<Date.now())||[]);
  readonly requestQueue=computed(()=>this.data()?.widgets.find(w=>w.id==='request_queue'));
  readonly requestStatus=computed(()=>this.data()?.widgets.find(w=>w.id==='request_status'));
  readonly upcoming=computed(()=>this.data()?.widgets.find(w=>w.id==='upcoming_work'));
  readonly secondary=computed(()=>this.data()?.widgets.filter(w=>!['marketing_followups','request_queue','request_status'].includes(w.id))||[]);
  readonly panels=computed(()=>this.secondary().filter(w=>!this.hiddenPanels().includes(w.id)));
  readonly actions=computed(()=>this.data()?.actions.filter(a=>a.label.toLowerCase().includes(this.newSearch().toLowerCase()))||[]);
  readonly filtered=computed(()=>this.filters().days!==90||!!this.filters().clientId||!!this.filters().ownerId);
  readonly number=number;readonly format=format;
  ngOnInit(){this.load();}ngOnDestroy(){this.request++;for(const timer of Object.values(this.optionTimers))clearTimeout(timer);}
  rank(id:string){const index=this.primary.indexOf(id);return index===-1?100:index;}
  async load(){const request=++this.request,filters={...this.filters()};this.busy.set(true);this.error.set('');try{const params=new URLSearchParams({days:String(filters.days)});if(filters.clientId)params.set('clientId',filters.clientId);if(filters.ownerId)params.set('ownerId',filters.ownerId);const data=await firstValueFrom(this.http.get<Dashboard>('/api/dashboard?'+params));if(request!==this.request)return;this.data.set(data);if(!this.clientOptions().length)this.clientOptions.set(data.filters.clients);if(!this.ownerOptions().length)this.ownerOptions.set(data.filters.owners);if(this.preferencesUser!==data.user.username){this.preferencesUser=data.user.username;this.readPreferences();}}catch(error:any){if(request===this.request)this.error.set(error.error?.message||'Check your connection and try again.');}finally{if(request===this.request)this.busy.set(false);}}
  searchOptions(type:'clients'|'owners',q:string){const key=type==='clients'?'client':'owner';if(key==='client')this.clientSearch.set(q);else this.ownerSearch.set(q);clearTimeout(this.optionTimers[key]);const version=this.optionVersions[key]=(this.optionVersions[key]||0)+1;this.optionTimers[key]=setTimeout(async()=>{try{const params=new URLSearchParams({type,q,page:'0',size:'20'});const result=await firstValueFrom(this.http.get<OptionPage>('/api/dashboard/options?'+params));if(this.optionVersions[key]!==version)return;if(key==='client')this.clientOptions.set(result.items);else this.ownerOptions.set(result.items);}catch(error:any){if(this.optionVersions[key]===version)this.error.set(error.error?.message||'Could not search filter options.');}},220);}
  chooseOption(type:'clients'|'owners',label:string){const options=type==='clients'?this.clientOptions():this.ownerOptions();const match=options.find(row=>String(row['label']).trim().toLocaleLowerCase()===label.trim().toLocaleLowerCase());const key=type==='clients'?'clientId':'ownerId';this.filters.update(filters=>({...filters,[key]:match?String(match['id']):''}));if(match){if(type==='clients')this.clientSearch.set(String(match['label']));else this.ownerSearch.set(String(match['label']));this.load();}else if(this.filters()[key])this.load();}
  setFilter(key:'days'|'clientId'|'ownerId',value:any){this.filters.update(filters=>({...filters,[key]:key==='days'?Number(value):String(value)}));this.load();}
  resetFilters(){this.filters.set({days:90,clientId:'',ownerId:''});for(const key of ['client','owner']){clearTimeout(this.optionTimers[key]);this.optionVersions[key]=(this.optionVersions[key]||0)+1;}this.clientSearch.set('');this.ownerSearch.set('');this.clientOptions.set(this.data()?.filters.clients||[]);this.ownerOptions.set(this.data()?.filters.owners||[]);this.load();}
  storageKey(){return 'info-crm-overview:'+this.preferencesUser;}
  defaults(){const data=this.data();if(!data)return;const primary=data.kpis.filter(k=>this.primary.includes(k.id));this.selectedKpis.set((primary.length?primary:data.kpis.filter(k=>['prospects','qualified_prospects','marketing_contacts','followups_due'].includes(k.id))).map(k=>k.id));this.hiddenPanels.set(this.secondary().filter(w=>!['service_trend','renewals','contract_value','prospect_stages','lead_growth'].includes(w.id)).map(w=>w.id));}
  readPreferences(){this.defaults();try{const stored=JSON.parse(localStorage.getItem(this.storageKey())||'null');if(stored&&Array.isArray(stored.kpis)&&Array.isArray(stored.hiddenPanels)){this.selectedKpis.set(stored.kpis.filter((id:unknown)=>this.data()?.kpis.some(k=>k.id===id)));this.hiddenPanels.set(stored.hiddenPanels.filter((id:unknown)=>typeof id==='string'));}}catch{}}
  savePreferences(){try{localStorage.setItem(this.storageKey(),JSON.stringify({kpis:this.selectedKpis(),hiddenPanels:this.hiddenPanels()}));}catch{}}
  toggleKpi(id:string){this.selectedKpis.update(ids=>ids.includes(id)?ids.filter(key=>key!==id):[...ids,id]);this.savePreferences();}
  togglePanel(id:string){this.hiddenPanels.update(ids=>ids.includes(id)?ids.filter(key=>key!==id):[...ids,id]);this.savePreferences();}
  restoreDefaults(){this.defaults();this.savePreferences();}
  openDialog(dialog:HTMLDialogElement){this.newSearch.set('');dialog.showModal();}
  create(resource:string,dialog:HTMLDialogElement){dialog.close();this.open(resource,undefined,true);}
  open(resource:string,id?:number,create=false){this.openResource.emit({resource,id,create});}
  cardIcon(card:Card){return card.resource==='clients'?'building':card.resource==='contracts'?'file':card.resource==='requests'?'message':card.resource==='users'?'users':card.resource==='potentialclients'?'megaphone':card.resource==='events'?'calendar':'activity';}
  change(card:Card){if(card.previous===0)return 'No activity in the preceding period';return card.change==null?'':`${card.change>0?'+':''}${card.change}% vs preceding ${this.data()?.days} days`;}
  statusTotal(){return this.requestStatus()?.rows.reduce((sum,row)=>sum+Number(row['value']),0)||0;}
  share(row:Row){return this.statusTotal()?Number(row['value'])/this.statusTotal()*100:0;}
  statusColor(label:string){return label==='Completed'||label==='Closed'?'#15803d':label==='Under review'?'#b45309':'#4f46e5';}
  reloadPage(){location.reload();}
}
