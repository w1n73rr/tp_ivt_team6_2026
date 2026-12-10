# ИИ-помощник для подготовки к экзаменам

Студент загружает учебный материал, создаёт по нему тест, проходит его и возвращается к результатам в истории.

## Быстрый старт

Нужны Git, Docker с Linux-контейнерами и Compose **2.24.4+**. JDK и Node устанавливаются внутри сборочных образов. Клонируйте репозиторий и перейдите в его корень:

```bash
git clone https://github.com/w1n73rr/tp_ivt_team6_2026.git
cd tp_ivt_team6_2026
docker compose ls
```

Для приёмки переключитесь на объявленный в [release notes](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Release-notes) тег. Сейчас окончательный RC ещё не объявлен.
Если Compose проекта уже запущен, используйте его имя, исходные файлы и `.env`; не создавайте параллельный стенд. Локальное имя проекта — `tp_ivt_team6_2026`.
Только при первом запуске скопируйте `.env.example` в `.env`. Заполните четыре независимых случайных значения: `POSTGRES_PASSWORD`, `JWT_SECRET`, `S3_ACCESS_KEY`, `S3_SECRET_KEY` (например, каждое через `openssl rand -hex 32`). Существующий `.env` не перезаписывайте.

Для реальной генерации: `ML_PROVIDER=cloudru`, свой `CLOUDRU_API_KEY`, `CLOUDRU_MODEL=deepseek-ai/DeepSeek-V4.1-Flash-1017`. Ключ остаётся только на сервере. Без ключа генерация не работает; вход, материалы и сохранённые тесты доступны при наличии их данных.

```bash
docker compose -p tp_ivt_team6_2026 config --quiet
docker compose -p tp_ivt_team6_2026 up -d --build --wait
docker compose -p tp_ivt_team6_2026 ps
```

Если существующий проект использует override, добавьте его исходные `-f` к каждой команде. Не заменяйте ими конфигурацию серверного проекта.
Откройте **http://localhost:3000**, зарегистрируйте синтетического пользователя. Загрузите [учебный TXT](https://raw.githubusercontent.com/wiki/w1n73rr/tp_ivt_team6_2026/assets/database_basics.txt), создайте тест из пяти вопросов, пройдите его и откройте результат. Это smoke-проверка; полный [набор критериев](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Acceptance-scenarios) проверяется отдельно.

Остановка без удаления данных: `docker compose -p tp_ivt_team6_2026 stop`. Не выполняйте `down -v`. Перед обновлением существующей БД нужна резервная копия: Flyway применяет миграции при старте.

## Стенд и демо-аккаунты

[Приложение](http://84.54.56.192) · [Swagger](http://84.54.56.192/swagger-ui/index.html).
Установленная версия и доступность пока требуют подтверждения перед показом; свежий код в GitHub не доказывает обновление ВМ.
Доступ к отдельному синтетическому демо-аккаунту передаёт PO непублично; паролей и токенов в README/Wiki нет.

## Тесты

Локальные FE-проверки требуют Node из диапазона `^22.22.3`, `^24.15.0` или `>=26` и npm; BE — JDK **25**.

```bash
npm --prefix frontend ci
npm --prefix frontend test -- --watch=false
npm --prefix frontend run build
node --test .github/scripts/changes.test.mjs tests/checks/generation-check.test.mjs
```

[Backend-тесты и отдельная тестовая БД](backend/TESTING.md) · [API](tests/api/README.md) · [UI](tests/ui/README.md) · [Actions](https://github.com/w1n73rr/tp_ivt_team6_2026/actions).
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

[Обзор продукта](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Product-overview) · [Истории и критерии](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Acceptance-scenarios) · [Контракт API](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/API-contract) · [Архитектура](docs/architecture.md) · [Ограничения](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Known-limitations) · [Release notes](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Release-notes).

[Wiki](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki) · [Доска](https://github.com/users/w1n73rr/projects/1) · [Issues](https://github.com/w1n73rr/tp_ivt_team6_2026/issues).
Ветки `feature/tpivt6_26-<issue>-<имя>` или `fix/...`; Conventional Commits с тем же ключом. PR → `dev`, после проверок выпуск → `master`. В PR — ссылка на Issue и шаги проверки; в Issue — PR, CI проверенного SHA, независимое ревью и применимый QA. Текущие решения фиксируются комментариями. [Архив переноса](https://github.com/w1n73rr/tp_ivt_team6_2026/wiki/Migration).
