import {Component, DestroyRef, ElementRef, EventEmitter, Output, ViewChild, inject} from '@angular/core';
import {takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {DatePipe} from '@angular/common';
import {HttpClient, HttpErrorResponse} from '@angular/common/http';
import {FormsModule} from '@angular/forms';
import {Icon} from './icon';

interface RecordRef {resource: string; id: number; date: string | null}
interface ClientOption {id: number; clientname: string}
interface Evidence {
  tool: string;
  result: {
    notes?: {id: number; interaction_id: number}[];
    counts?: Record<string, number>;
    from?: string;
    through?: string;
    total?: number;
    liveCount?: number;
    openCount?: number;
  };
}
interface Reply {answer: string; conversationId: string; references: RecordRef[]; evidence: Evidence[]}
interface Source {label: string; date: string | null; target?: {resource: string; id: number}}
interface Exchange {question: string; answer: string; sources: Source[]; facts: string[]}

const labels: Record<string,string> = {
  clients:'Client', requests:'Request', contracts:'Contract', interactionservices:'Interaction', interactionlogs:'Interaction note'
};

@Component({
  selector: 'crm-assistant', standalone: true, imports: [DatePipe, FormsModule, Icon],
  templateUrl: './assistant.html', styleUrl: './assistant.css'
})
export class AssistantPage {
  private http = inject(HttpClient);
  private destroy = inject(DestroyRef);
  @Output() openRecord = new EventEmitter<{resource: string; id: number}>();
  @Output() expired = new EventEmitter<void>();
  @ViewChild('editor') editor?: ElementRef<HTMLTextAreaElement>;
  availability: 'checking' | 'ready' | 'unavailable' = 'checking';
  clients: ClientOption[] = [];
  clientId: number | null = null;
  exchanges: Exchange[] = [];
  question = '';
  sending = false;
  conversationId?: string;
  error = '';
  needsRestart = false;
  readonly prompts = [
    {icon:'activity', title:'Client activity', text:'What happened with this client in the last 30 days?'},
    {icon:'message', title:'Open requests', text:'Which requests are still open for this client?'},
    {icon:'file', title:'Contract status', text:'Which contracts are live for this client?'}
  ];

  ngOnInit() {
    this.checkStatus();
    this.http.get<{items: ClientOption[]}>('/api/records/clients?active=true&page=0&size=50')
      .pipe(takeUntilDestroyed(this.destroy)).subscribe({
        next: page => this.clients = page.items,
        error: (err: HttpErrorResponse) => { if (err.status === 401) this.expired.emit(); }
      });
  }

  checkStatus() {
    this.availability = 'checking';
    this.http.get<{status:string}>('/api/assistant/status').pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: response => this.availability = response.status === 'UP' ? 'ready' : 'unavailable',
      error: () => this.availability = 'unavailable'
    });
  }

  newConversation() {
    this.conversationId = undefined;
    this.exchanges = [];
    this.question = '';
    this.error = '';
    this.needsRestart = false;
    this.clientId = null;
    this.editor?.nativeElement.focus();
  }

  usePrompt(text: string) {
    this.question = text;
    this.editor?.nativeElement.focus();
  }

  send() {
    const question = this.question.trim();
    if (!question || question.length > 1000 || this.sending || this.needsRestart || this.availability !== 'ready') return;
    if (this.clientId !== null && (!Number.isSafeInteger(this.clientId) || this.clientId < 1)) {
      this.error = 'Enter a positive client ID or leave the client field empty.';
      return;
    }
    this.sending = true;
    this.error = '';
    this.http.post<Reply>('/api/assistant/chat', {
      question, ...(this.clientId ? {clientId: this.clientId} : {}),
      ...(this.conversationId ? {conversationId: this.conversationId} : {})
    }).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: reply => {
        this.conversationId = reply.conversationId;
        this.exchanges.push({question, answer: reply.answer, sources: this.sources(reply), facts: this.facts(reply)});
        this.question = '';
        this.sending = false;
      },
      error: (err: HttpErrorResponse) => {
        this.sending = false;
        if (err.status === 401) { this.expired.emit(); return; }
        if ([403,404,409].includes(err.status)) {
          this.exchanges = [];
          this.needsRestart = !!this.conversationId;
        }
        const messages: Record<number,string> = {
          400:'Check the question and client ID.',
          403:'Your account cannot read the requested CRM records.',
          404:'The client or conversation is unavailable. Check the client ID or start a new conversation.',
          409:'The conversation or its permissions changed. Start a new conversation to refresh your scope.',
          429:'Assistant capacity is full. Retry after ' + (err.headers.get('Retry-After') || 'a few') + ' seconds.'
        };
        this.error = messages[err.status] || (err.status === 503 && typeof err.error?.message === 'string'
          ? err.error.message : 'The assistant could not finish this request. Your question is ready to retry.');
        if ([0,502,503,504].includes(err.status)) this.checkStatus();
      }
    });
  }

  private sources(reply: Reply): Source[] {
    const notes = reply.evidence.flatMap(e => e.result.notes || []);
    return reply.references.filter(ref => Object.hasOwn(labels, ref.resource)).map(ref => {
      const parent = ref.resource === 'interactionlogs' ? notes.find(n => n.id === ref.id)?.interaction_id : undefined;
      const target = ref.resource === 'interactionlogs'
        ? (parent ? {resource:'interactionservices', id:parent} : undefined) : {resource:ref.resource, id:ref.id};
      return {label: labels[ref.resource] + ' #' + ref.id + (parent ? ' · Interaction #' + parent : ''), date:ref.date, target};
    });
  }

  private facts(reply: Reply): string[] {
    return reply.evidence.flatMap(({tool,result}) => {
      switch (tool) {
        case 'getClientActivity': return [result.from + ' – ' + result.through + ' · ' +
          Object.entries(result.counts || {}).map(([name,count]) => count + ' ' + name).join(', ')];
        case 'getContractStatus': return [result.liveCount + ' live contracts of ' + result.total];
        case 'getOpenRequests': return [result.openCount + ' open requests'];
        case 'findAccessibleClients': return [result.total + ' matching clients'];
        default: return [];
      }
    });
  }
}
