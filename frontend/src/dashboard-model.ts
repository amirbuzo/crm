export type Row=Record<string,any>;
export interface Card{id:string;label:string;value:number;resource:string;description:string;tone:string;previous?:number;change?:number|null;}
export interface Widget{id:string;title:string;type:string;description:string;resource:string;columns:{key:string;label:string}[];rows:Row[];}
export interface Dashboard{workspace:string;user:{name:string;username:string};days:number;generatedAt:string;kpis:Card[];widgets:Widget[];filters:{clients:Row[];owners:Row[]};actions:{label:string;resource:string;create:boolean}[];}
export interface OptionPage{items:Row[];total:number;page:number;size:number;totalPages:number;hasNext:boolean;hasPrevious:boolean;}
export function number(value:any){return typeof value==='number'?new Intl.NumberFormat(undefined,{maximumFractionDigits:2}).format(value):value??'—';}
export function format(value:any,key:string){if(value==null)return '—';if(['expires','starts','opened','due','time'].includes(key)){const date=new Date(value);return Number.isNaN(date.getTime())?String(value):new Intl.DateTimeFormat(undefined,{month:'short',day:'numeric',hour:key==='time'?'2-digit':undefined,minute:key==='time'?'2-digit':undefined}).format(date);}return number(value);}
