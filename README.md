# ИИ-помощник для подготовки к экзаменам

Студент загружает учебный материал, создаёт по нему тест, проходит его и возвращается к результатам в истории.

## Быстрый старт

Нужны Git, Docker с Linux-контейнерами, Compose **2.24.4+** и Python **3.10+** для создания локального `.env`. JDK и Node устанавливаются внутри сборочных образов. Для приёмки возьмите тег из [описания выпуска](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Release-notes). При первом клонировании добавьте после `git clone` параметр `--branch` с именем опубликованного тега. Без параметра команда загрузит основную ветку.

```bash
git clone https://github.com/w1n73rr/tp_ivt_team6_2026.git
cd tp_ivt_team6_2026
git rev-parse HEAD
docker compose ls
```

Сверьте полученный SHA с выбранным выпуском. **Если проект уже есть**, даже если работает только хранилище, вернитесь в его исходный каталог. Посмотрите столбец `CONFIG FILES` и передайте исходные файлы в том же порядке через `-f` после `docker compose -p tp_ivt_team6_2026`. Используйте прежний `.env`. Не запускайте вторую копию поверх существующих данных.

Только при первом запуске создайте `.env`:

```bash
python3 deploy/scripts/init-local-env.py
```

В Windows PowerShell используйте `py -3 deploy/scripts/init-local-env.py` (либо `python`, если так установлен Python). Скрипт копирует `.env.example` и генерирует **четыре независимых случайных значения**: пароль PostgreSQL (`POSTGRES_PASSWORD`), ключ подписи сессий (`JWT_SECRET`), ключ и секрет файлового хранилища (`S3_ACCESS_KEY`, `S3_SECRET_KEY`). Значения не печатаются, существующий файл не изменяется. Если `.env` уже есть, пропустите создание; смена его секретов может нарушить доступ к существующим данным.

`.env.example` — публичный шаблон имён параметров и безопасных значений по умолчанию. Настоящие локальные значения находятся только в игнорируемом Git файле `.env`. Ключ модели скрипт не генерирует: его выдаёт провайдер.

Если порт 5432 занят, укажите в `.env` свободный порт, например `POSTGRES_PORT=15432`. Это изменит только порт на вашем компьютере. При конфликте с файловым хранилищем аналогично измените `S3_PORT` (по умолчанию 8333). После правки повторите команды ниже.

**Для генерации новых тестов** настройте в локальном `.env` значения `ML_PROVIDER=cloudru`, `CLOUDRU_MODEL=deepseek-ai/DeepSeek-V4.1-Flash-1017` и свой `CLOUDRU_API_KEY`. Для проверки запуска без генерации ключ не нужен.

```bash
docker compose -p tp_ivt_team6_2026 config --quiet
docker compose -p tp_ivt_team6_2026 up -d --build --wait
docker compose -p tp_ivt_team6_2026 ps
```

**Как проверить запуск без ключа.** В выводе `ps` четыре сервиса должны быть `healthy`. Откройте [localhost:3000](http://localhost:3000), зарегистрируйтесь с учебными данными и загрузите [конспект TXT](https://raw.githubusercontent.com/wiki/w1n73rr/tp_ivt_team6_2026/assets/database_basics.txt). Выберите или создайте предмет. Обновите «Мои материалы» и откройте конспект. Вы должны увидеть исходный текст.

С настроенной моделью пройдите [три сценария](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/User-journeys). [Критерии приёмки](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Acceptance-scenarios).

На [чистой установке RC2 под Windows](https://github.com/w1n73rr/tp_ivt_team6_2026/issues/221#issuecomment-7702325894) скачивание образов заняло 6 минут 52 секунды, весь запуск с проверкой — около 22 минут. В RC2 четыре значения создавали вручную. Время запуска этой версии со скриптом нужно измерить отдельно.

Остановка без удаления данных: `docker compose -p tp_ivt_team6_2026 stop`. Не выполняйте `down -v`. Перед обновлением существующей БД нужна резервная копия: Flyway применяет миграции при старте.

## Стенд и демо-аккаунты

[Приложение](http://84.54.56.192) · [Swagger](http://84.54.56.192/swagger-ui/index.html).
Фактические версия и результаты проверки фиксируются в [release notes](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Release-notes). Перед показом проверьте доступность стенда; свежий код в GitHub сам по себе не доказывает обновление ВМ.
Доступ к отдельному синтетическому демо-аккаунту передаёт PO непублично; паролей и токенов в README/Wiki нет.

## Тесты

Локальные FE-проверки требуют Node из диапазона `^22.22.3`, `^24.15.0` или `>=26` и npm; BE — JDK **25**.

```bash
npm --prefix frontend ci
npm --prefix frontend test -- --watch=false
npm --prefix frontend run build
node --test .github/scripts/changes.test.mjs tests/checks/generation-check.test.mjs
python3 -m unittest discover -s tests/checks -p "test_init_local_env.py"
```

[Backend-тесты и отдельная тестовая БД](docs/backend/TESTING.md) · [API: материалы, генерация и попытки](tests/api/README.md) · [UI](tests/ui/README.md) · [Actions](https://github.com/w1n73rr/tp_ivt_team6_2026/actions).
Рабочую БД для интеграционных тестов не использовать. Реальный ML-прогон запускается отдельно вручную; обычный CI не доказывает доступность внешней модели.

## Структура репозитория

| Путь | Назначение |
|---|---|
| `frontend/` | Angular, интерфейс, nginx и unit-тесты |
| `backend/` | Spring Boot, миграции, API, тесты и OpenAPI |
| `tests/` | Внешние API/UI-проверки и синтетические материалы |
| `deploy/` | Образы, Compose-дополнения и серверный CD |
| `.github/` | CI, поиск секретов и правила выбора проверок |
| `docs/` | Отчёты и технические инструкции; исторические заметки отделены от текущего выпуска |

## Документация и работа команды

[Повторная генерация и начало попытки заново](docs/repeat-test-and-generation.md).

[Обзор продукта](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Product-overview) · [Истории и критерии](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Acceptance-scenarios) · [Контракт API](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/API-contract) · [Архитектура](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Architecture) · [Схема БД](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Data-model) · [Ограничения](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Known-limitations) · [Release notes](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Release-notes).

[Wiki](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki) · [Доска](https://github.com/users/w1n73rr/projects/1) · [Issues](https://github.com/w1n73rr/tp_ivt_team6_2026/issues).
Ветки `feature/tpivt6_26-<issue>-<имя>` или `fix/...`; Conventional Commits с тем же ключом. PR → `dev`, после проверок выпуск → `master`. В PR — ссылка на Issue и шаги проверки; в Issue — PR, CI проверенного SHA, независимое ревью и применимый QA. Текущие решения фиксируются комментариями. [Архив переноса](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Migration).
