import {Directive,ElementRef,inject,AfterViewInit,OnDestroy} from '@angular/core';
/** Native dialogs provide focus containment, Escape and an inert background. */
@Directive({selector:'dialog[crmModal]',standalone:true})
export class Modal implements AfterViewInit,OnDestroy {
  private element=inject<ElementRef<HTMLDialogElement>>(ElementRef);private opener=document.activeElement as HTMLElement|null;
  ngAfterViewInit(){this.element.nativeElement.showModal();}
  ngOnDestroy(){this.element.nativeElement.close();if(this.opener?.isConnected)this.opener.focus();}
}
