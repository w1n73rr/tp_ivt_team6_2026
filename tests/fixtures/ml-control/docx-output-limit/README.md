# Контроль DOCX: 10 вопросов с несколькими ответами

Связан с дефектом tpivt6_26-163. `lecture.docx` — воспроизводимый контрольный
документ с теми же 16 учебными абзацами, что и
`tests/ui/src/test/resources/generation/lecture.txt`. Это **не оригинальный файл**
ручной проверки 26 ноября: он к карточке не приложен. Размер 1783 байта,
SHA-256 `bc69250d31efb5576e221a8d4ece248ac3a74e41538bf56bf3da2851c9c87176`.

Настройки: 10 / MEDIUM / MULTIPLE_CHOICE, Cloud.ru,
`deepseek-ai/DeepSeek-V4-Flash`, temperature 0.2, reasoning — режим провайдера.
Нормальный путь включает генерацию и проверку содержания, до шести обращений
при исправлениях. Вызовы оплачиваются. Не запускайте эту проверку на каждый push.

После настройки серверного ключа по `docs/backend/CLOUDRU.md` запустите существующий
Compose проекта. Следующая команда создаёт отдельного тестового пользователя,
загружает DOCX через API и проверяет COMPLETED, сохранение ровно одного теста
с десятью вопросами, повторное чтение списка, идемпотентность, 401 и 404:

```bash
node --input-type=module -e "import {checkGeneration} from './tests/checks/generation-check.mjs'; await checkGeneration({baseUrl:'http://localhost:8080',file:'tests/fixtures/ml-control/docx-output-limit/lecture.docx',questionCount:10,difficulty:'MEDIUM',questionType:'MULTIPLE_CHOICE'});"
```

Команда выполняется из корня репозитория; нужен Node.js 24+. Укажите порт своего
backend. Тестовые записи остаются в БД. Отчёт без JWT и ключа:
`tests/checks/test-results/generation.json`.
После принятия изменения в dev аналогичный платный прогон доступен вручную в
Actions → «Реальная генерация DEV» → scenario `docx-10-multiple`.
Если UI ещё показывает поля workflow из master, после авторизации GitHub CLI:
`gh workflow run ml-dev.yml --ref dev -f scenario=docx-10-multiple`.
Обычный CI использует управляемую модель и баланс не расходует.

Разбор замеров, настройки и границы подтверждения: `docs/backend/ML-163.md`.
