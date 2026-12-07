// Figma → Plugins → Development → Scripter. Default: read-only audit.
// Set APPLY = true only after checking the printed frame manifest.
// Does not edit originals. Re-running replaces nothing; it creates a dated review page.
const APPLY = false;
const SOURCE_PAGE = '0:1';
const SOURCE_MENU = '209:435';
const page = await figma.getNodeByIdAsync(SOURCE_PAGE);
if (!page || page.type !== 'PAGE') throw Error('Expected source page 0:1');
const sources = page.findAll(n => n.type === 'FRAME' && n.width >= 1200 && n.width <= 1600 && ['PAGE','SECTION'].includes(n.parent.type));
const manifest = sources.map(n => ({id:n.id, name:n.name, width:n.width, height:n.height}));
console.log('Sources / compare with 166-frame-manifest.json', manifest);
if (!APPLY) { figma.notify(`Пробный режим: ${sources.length} экранов, изменений нет`); return; }
if (!await figma.getNodeByIdAsync(SOURCE_MENU)) throw Error('Canonical menu source missing');
const output = figma.createPage(); output.name = 'MVP / Проверка 164–166 / '+new Date().toISOString().slice(0,10);
await figma.setCurrentPageAsync(output);
await figma.loadFontAsync({family:'Inter',style:'Regular'});
await figma.loadFontAsync({family:'Inter',style:'Bold'});
const color = hex => ({r:parseInt(hex.slice(0,2),16)/255,g:parseInt(hex.slice(2,4),16)/255,b:parseInt(hex.slice(4,6),16)/255});
const fill = hex => [{type:'SOLID',color:color(hex)}];
function box(parent,name,x,y,w,h,bg,r=0) { const n=figma.createFrame(); n.name=name;n.resize(w,h);n.fills=fill(bg);n.cornerRadius=r;parent.appendChild(n);n.x=x;n.y=y;return n; }
function text(parent,value,x,y,size=14,bold=false,hex='17243b') {const n=figma.createText();n.fontName={family:'Inter',style:bold?'Bold':'Regular'};n.fontSize=size;n.characters=value;n.fills=fill(hex);parent.appendChild(n);n.x=x;n.y=y;return n;}
const paths={brand:['M2 8l10-5 10 5-10 5L2 8z','M6 10v7c4 3 8 3 12 0v-7','M22 8v8'],home:['M3 10l9-7 9 7v10H3V10z','M9 20v-7h6v7'],folder:['M3 6h7l2 3h9v11H3V6z'],tests:['M8 6h13M8 12h13M8 18h13','M3 5h1v2H3zM3 11h1v2H3zM3 17h1v2H3z'],history:['M3 11a9 9 0 1 1 2 7','M3 4v7h7','M12 7v5l3 2'],profile:['M16 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0z','M4 21v-2a8 8 0 0 1 16 0v2']};
function icon(parent,key,x,y) {const n=figma.createNodeFromSvg(`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#cad6eb" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">${paths[key].map(d=>`<path d="${d}"/>`).join('')}</svg>`);parent.appendChild(n);n.x=x;n.y=y;}
// One editable main component per active section, then instances on every screen.
const menus={}; const entries=[['dashboard','Главная','home'],['materials','Мои материалы','folder'],['tests','Тесты','tests'],['history','История тестов','history'],['profile','Профиль','profile']];
for (let a=0;a<entries.length;a++) {const active=entries[a][0];const c=figma.createComponent();output.appendChild(c);c.name='MVP / Меню / '+active;c.resize(244,900);c.fills=fill('132f67');c.x=a*260;c.y=-1100;icon(c,'brand',28,28);text(c,'ИИ-помощник',58,28,14,true,'ffffff');
 for(let i=0;i<entries.length;i++){const [key,label,glyph]=entries[i];const y=84+i*50+(i===4?30:0);if(key===active)box(c,'Активный раздел',14,y,216,38,'304b7e',8);icon(c,glyph,27,y+10);text(c,label,54,y+11,13,key===active,'cad6eb');}
 box(c,'Разделитель',28,293,188,1,'304b7e');const account=box(c,'Личный кабинет',14,756,216,126,'244779',10);account.constraints={horizontal:'LEFT_RIGHT',vertical:'MAX'};text(account,'Пользователь',18,18,13,true,'ffffff');text(account,'Личный кабинет',18,42,11,false,'cad6eb');const out=box(account,'Выйти',10,78,172,36,'244779',8);out.strokes=fill('71819b');text(out,'Выйти',64,10,12,false,'ffffff');menus[active]=c;
}
function activeFor(name){return /profile|Профиль/i.test(name)?'profile':/История|истори|history/i.test(name)?'history':/материал|Загрузка|генераци|готов/i.test(name)?'materials':'tests';}
function addMenu(f,active){const n=menus[active].createInstance();f.appendChild(n);n.x=0;n.y=0;n.resize(244,Math.min(f.height,1088));}
const report=[];
for(let i=0;i<sources.length;i++) {const source=sources[i];const f=source.clone();output.appendChild(f);f.name=`[${source.id}] ${source.name}`;f.x=(i%4)*1700;f.y=Math.floor(i/4)*1850;
 let oldWidth=source.findAll(n=>n.x===0&&n.y===0&&n.width>=200&&n.width<=300&&n.height>=source.height*.8).map(n=>n.width)[0]??220;
 const children=[...f.children];
 for(const n of children){if(n.x>=0&&n.x+n.width<=oldWidth+1&&n.height>0){n.visible=false;continue;}if(n.x>=oldWidth-1)n.x+=244-oldWidth;
   // Remove obsolete global search/header in flat imported history and result screens.
   if(/^(201:|253:)/.test(source.id)&&n.y<82&&n.x>=220)n.visible=false;
 }
 // Hide nested sidebar groups/instances by their original absolute bounds; never hide main content.
 for(const n of f.findAll(n=>n.type==='INSTANCE'||n.type==='GROUP'||n.type==='FRAME')) {const b=n.absoluteBoundingBox;const fb=f.absoluteBoundingBox;if(b&&fb&&b.x-fb.x>=0&&b.x-fb.x+b.width<=oldWidth+1&&b.height>100)n.visible=false;}
 addMenu(f,activeFor(source.name));
 // Rebuild every profile state with the same two-column form as the application.
 if(source.id.startsWith('244:') && /profile/.test(source.name)) {
   for(const n of f.children)n.visible=false;
   f.resize(1440,1088);f.fills=fill('f3f6fc');addMenu(f,'profile');
   text(f,'Главная / Профиль',280,40,14,false,'71819b');text(f,'Профиль',280,78,32,true);
   text(f,'Просматривайте данные аккаунта и управляйте доступом.',280,126,14,false,'71819b');
   const left=box(f,'Данные аккаунта',280,174,548,464,'ffffff',16);
   const right=box(f,'Безопасность',852,174,548,556,'ffffff',16);
   for(const [panel,caption,title] of [[left,'Личные данные','Данные аккаунта'],[right,'Безопасность','Смена пароля']]){
     panel.strokes=fill('dce5f2');text(panel,caption,28,28,12,false,'71819b');text(panel,title,28,56,20,true);
   }
   function field(panel,label,value,y){text(panel,label,28,y,14);const input=box(panel,label+' / поле',28,y+28,492,46,'ffffff',8);input.strokes=fill('dce5f2');if(value)text(input,value,14,14,14);}
   field(left,'Имя','Мария',138);field(left,'Логин','student_demo',232);
   text(left,'После изменения логина войдите заново.',28,330,13,false,'71819b');
   const save=box(left,'Сохранить данные',28,380,180,44,'275ff5',8);text(save,'Сохранить данные',16,14,14,true,'ffffff');
   text(right,'Для изменения пароля подтвердите текущий пароль.',28,110,13,false,'71819b');
   field(right,'Текущий пароль','',166);field(right,'Новый пароль','',260);field(right,'Повторите новый пароль','',354);
   const submit=box(right,'Сменить пароль',28,464,160,44,'275ff5',8);text(submit,'Сменить пароль',16,14,14,true,'ffffff');
   const stateMessage=/loading/.test(source.name)?'Загружаем профиль…':/load_error/.test(source.name)?'Не удалось загрузить профиль. Повторить':/mismatch/.test(source.name)?'Пароли не совпадают':/current_password_invalid/.test(source.name)?'Неверный текущий пароль':/policy/.test(source.name)?'Проверьте правила нового пароля':/unchanged/.test(source.name)?'Новый пароль должен отличаться от текущего':/submitting/.test(source.name)?'Сохраняем…':/unknown_outcome/.test(source.name)?'Не удалось подтвердить смену пароля. Перейти ко входу':'';
   if(stateMessage)text(f,stateMessage,280,770,14,false,'bb293d');
 }
 for(const n of f.findAll(n=>n.type==='TEXT'&&/^00:\d\d:\d\d$/.test(n.characters))) {for(const font of n.getRangeAllFontNames(0,n.characters.length))await figma.loadFontAsync(font);n.characters=n.characters.slice(3);}
 report.push({source:source.id,result:f.id,name:f.name});
}
// New server-driven states: synthetic names only; same menu/colors as current frontend.
const states=[['QUEUED','Генерация в очереди',0],['PREPARING','Читаем текст материала',0],['PREPARING_PROMPT','Подготавливаем запрос к модели',1],['WAITING_FOR_MODEL','Ожидаем ответ модели',1],['RECEIVING_RESPONSE','Получаем ответ модели',1],['GENERATING','Генерируем вопросы',1],['VALIDATING','Проверяем структуру вопросов',2],['REVIEWING_CONTENT','Проверяем содержание вопросов',2],['REVISING','Исправляем вопросы после проверки',1],['VALIDATED','Вопросы проверены, подготавливаем сохранение',2],['SAVING','Сохраняем тест',2],['COMPLETED','Тест готов',2],['FAILED','Не удалось создать тест',2],['CONNECTION','Не удалось обновить статусы. Генерация может продолжаться.',1]];
let row=Math.ceil(sources.length/4);
function dashboard(f) {
 addMenu(f,'dashboard');text(f,'Здравствуйте!',280,36,32,true);text(f,'Продолжим подготовку к экзаменам',280,84,14,false,'71819b');text(f,'Быстрые действия',280,132,20,true);
 const actions=[['Мои материалы','Откройте список загруженных материалов'],['Загрузить материал','PDF, DOCX или TXT'],['Создать тест','Выберите материал для теста'],['Открыть тесты','Выберите тест для прохождения']];
 actions.forEach(([label,hint],j)=>{const a=box(f,label,280+(j%2)*572,176+Math.floor(j/2)*116,548,96,j===3?'275ff5':'ffffff',16);a.strokes=fill('dce5f2');text(a,label,24,24,15,true,j===3?'ffffff':'17243b');text(a,hint,24,54,13,false,j===3?'ffffff':'71819b');});
 [['Материалов','12'],['Тестов','8'],['Вопросов','65'],['Завершённых попыток','15']].forEach(([label,value],j)=>{const c=box(f,label,280+j*286,424,262,124,'ffffff',16);c.strokes=fill('dce5f2');text(c,label,24,24,14,false,'71819b');text(c,value,24,56,32,true);});
 const chart=box(f,'Ваша активность',280,572,1120,300,'ffffff',16);chart.strokes=fill('dce5f2');text(chart,'Ваша активность',24,24,20,true);text(chart,'Завершённые попытки за последние 7 дней',24,60,14,false,'71819b');
 [1,3,0,2,1,4,4].forEach((value,j)=>{if(value)box(chart,'Завершённые попытки',48+j*144,244-value*28,64,value*28,j===6?'275ff5':'b9c9eb',6);text(chart,String(value),68+j*144,218-value*28,13,false,'71819b');text(chart,String(j+1).padStart(2,'0')+'.12',58+j*144,260,12,false,'71819b');});
}
const defaultHome=box(output,'166 / Главная / без списка генераций',0,row*1850,1440,1088,'f3f6fc');dashboard(defaultHome);row++;
for(let i=0;i<states.length;i++){
 const [state,title,step]=states[i];
 const f=box(output,'166 / Главная / уведомление / '+state,(i%4)*1700,(row+Math.floor(i/4))*1850,1440,1088,'f3f6fc');dashboard(f);
 const toast=box(f,'Уведомление / нижний правый угол',1040,864,376,200,'ffffff',16);toast.strokes=fill('dce5f2');
 text(toast,'Учебный материал · пример',20,20,14,true);text(toast,'Закрыть',306,20,12,false,'71819b');
 const message=text(toast,title,20,60,14,true);message.textAutoResize='HEIGHT';message.resize(336,40);
 text(toast,state==='COMPLETED'?'Перейти к тесту':'Текущее состояние',20,150,13,false,'245edb');
}
row+=Math.ceil(states.length/4);
for(let i=0;i<states.length;i++){
 const [state,title,step]=states[i];const f=box(output,'166 / Отдельная страница состояния / '+state,(i%4)*1700,(row+Math.floor(i/4))*1850,1440,1088,'f3f6fc');addMenu(f,'materials');
 text(f,'Мои материалы / Генерация теста',280,36,14,false,'71819b');text(f,'Состояние генерации',280,80,32,true);
 const card=box(f,'Текущая задача / '+state,280,164,1120,336,'ffffff',16);card.strokes=fill('dce5f2');text(card,'Учебный материал · пример',24,24,18,true);text(card,'5 вопросов · Средняя сложность · Один ответ',24,66,14,false,'71819b');text(card,title,24,108,16,true,state==='FAILED'?'ce354b':'17243b');
 if(!['COMPLETED','FAILED'].includes(state)){['1. Подготовка','2. Генерация','3. Проверка и сохранение'].forEach((label,j)=>{text(card,label,24+j*320,160,14,j===step,j===step?'275ff5':'71819b');box(card,'Этап',24+j*320,190,280,3,j<step?'13875e':j===step?'275ff5':'d9e3f6');});}
 if(state==='FAILED')text(card,'Модель не успела ответить. Попробуйте повторить генерацию.',24,152,14);
 const btn=box(card,'Переход',24,246,230,44,'275ff5',8);text(btn,state==='COMPLETED'?'Перейти к тесту':state==='FAILED'?'Повторить генерацию':'На главную',16,14,14,true,'ffffff');if(state==='FAILED')text(card,'К настройкам',280,260,14,false,'245edb');
}
console.log('Result manifest — save for review',report);figma.currentPage.selection=[defaultHome];figma.viewport.scrollAndZoomIntoView([defaultHome]);figma.notify(`Подготовлены копии ${report.length} экранов и ${states.length} состояний. Исходники сохранены.`);
