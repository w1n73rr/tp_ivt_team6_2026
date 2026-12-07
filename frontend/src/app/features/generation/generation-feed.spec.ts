import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { GenerationFeed } from './generation-feed';
import { BackgroundGeneration, BackgroundJob } from './background-generation';

describe('Generation notifications', () => {
  const job = (status: 'RUNNING'|'COMPLETED'|'FAILED'): BackgroundJob => ({job:{id:'job',materialId:'material',status,version:3,stage:'GENERATING',quizId:status==='COMPLETED'?'saved':undefined,error:{code:'MODEL_TIMEOUT'}},parameters:{materialId:'material',name:'<img src=x onerror=alert(1)>',questionCount:5,difficulty:'MEDIUM',questionType:'SINGLE_CHOICE',language:'ru'}});
  function open(status: 'RUNNING'|'COMPLETED'|'FAILED') {
    const feed={items:signal([job(status)]),notifications:signal(['job']),error:signal(''),loading:signal(false),dismissed:signal<string[]>([]),reload:vi.fn(),dismiss:vi.fn()};
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:BackgroundGeneration,useValue:feed}]});
    const fixture=TestBed.createComponent(GenerationFeed);fixture.detectChanges();return {fixture,root:fixture.nativeElement as HTMLElement,feed};
  }
  it('renders names as text and shows three real stages without percentages', () => {
    const {root}=open('RUNNING');expect(root.querySelector('img')).toBeNull();
    expect(root.textContent).toContain('<img');expect(root.querySelectorAll('li').length).toBe(3);
    expect(root.querySelector('[aria-current=step]')?.textContent).toContain('Генерация');expect(root.textContent).not.toContain('%');
  });
  it('links only confirmed completion to the saved test in the table', () => {
    const {root}=open('COMPLETED');expect(root.querySelector('a.primary')?.getAttribute('href')).toBe('/tests?test=saved');
  });
  it('shows a safe terminal reason and a route to recovery for a failed run', () => {
    const {root}=open('FAILED');expect(root.textContent).toContain('Модель не успела ответить');
    expect(root.querySelector('a.primary')).toBeNull();expect(root.querySelector('a')?.getAttribute('href')).toBe('/generation-jobs/job');
  });
  it('uses the fixed toast stack outside page content, and allows dismissal', () => {
    const {fixture,root,feed}=open('COMPLETED');fixture.componentRef.setInput('toast',true);fixture.detectChanges();
    expect(root.querySelector('.toast-stack')).not.toBeNull();expect(root.querySelector('h2')).toBeNull();
    root.querySelector<HTMLButtonElement>('.dismiss')!.click();expect(feed.dismiss).toHaveBeenCalledWith('job');
  });
});
