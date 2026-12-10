# Архитектура приложения

Сверено по Compose, nginx.conf и конфигурации dev от 10 декабря. Соответствие установленной ВМ проверяется отдельно по образам/SHA; окончательного RC пока нет.

```mermaid
flowchart LR
    U[Браузер студента] -->|HTTP 80 на ВМ / 3000 локально| F[nginx + Angular 22]
    F -->|REST /api, WebSocket /api/ws/generation| B[Spring Boot 4 / Java 25 :8080]
    B -->|JDBC SQL :5432| D[(PostgreSQL 16.16)]
    B -->|S3 HTTP :8333| S[SeaweedFS 4.56]
    B -->|HTTPS :443, Chat Completions| L[Cloud.ru Foundation Models]
```

- **Браузер/nginx:** статический интерфейс и прокси API, WebSocket и Swagger. Только frontend публикует порт 80 на ВМ. В локальном Compose FE доступен на 127.0.0.1:3000, BE/DB/S3 — только loopback. Серверный override убирает публикацию внутренних портов.
- **BE:** проверяет JWT/владельца, сохраняет материалы, тесты, ответы/попытки, формирует результат. Фоновая задача хранится в БД, изменения статуса приходят по WebSocket с возможностью чтения через API.
- **PostgreSQL:** пользователи, принадлежность ресурсов, задания генерации, тесты/попытки и отзыв сессий; миграции Flyway. SQL-доступ из backend через JPA/JDBC.
- **SeaweedFS:** исходные файлы материалов по S3. Данные в постоянном томе `seaweeddata`, БД — `pgdata`. Секреты в окружении, не в схеме/репозитории.
- **LLM:** выбран Cloud.ru, модель `deepseek-ai/DeepSeek-V4.1-Flash-1017`; получает извлечённый учебный текст и возвращает вопросы в JSON. Внутренний клиент проверяет формат/качество. Доступность модели — отдельный live-прогон, не следствие зелёного unit-CI. OpenRouter — поддерживаемая альтернативная конфигурация, не автоматический failover.
- **Доступ:** пароль хранится хешем, новые пароли — PBKDF2-SHA256, старые BCrypt читаются совместимым encoder. Смена пароля отзывает прежние сессии. Refresh-токенов нет.

Исходники: [Compose](https://github.com/w1n73rr/tp_ivt_team6_2026/blob/dev/docker-compose.yml), [серверный override](https://github.com/w1n73rr/tp_ivt_team6_2026/blob/dev/deploy/compose/server.yml), [nginx](https://github.com/w1n73rr/tp_ivt_team6_2026/blob/dev/frontend/nginx.conf). Версии из Dockerfile не являются SHA установленного стенда.
