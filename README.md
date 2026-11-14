# Media Portal CMS

**Группа:** BHEMBD-25  
**Студент:** Арсений Паниклов

Итоговый проект по Java: backend системы управления мультиформатным контентом
для медиа-портала.

## Возможности

- CRUD для статей, видео и подкастов;
- регистрация редакторов и HTTP Basic-аутентификация;
- публичное чтение контента и защищённое управление;
- PostgreSQL для пользователей и контента;
- Redis Sorted Set для рейтинга популярности;
- атомарный счётчик просмотров;
- Redis-кэш карточек контента через `@Cacheable`;
- Docker Compose для приложения, PostgreSQL и Redis;
- OpenAPI-описание API.

## Модель контента

- `ARTICLE`: заголовок, текст, автор, дата публикации;
- `VIDEO`: заголовок, URL и длительность;
- `PODCAST`: заголовок, URL аудио и список эпизодов.

Общие поля хранятся в таблице `contents`; тип задаётся значением
`ARTICLE`, `VIDEO` или `PODCAST`.

## Запуск

```powershell
Copy-Item .env.example .env
docker compose up --build -d
docker compose logs -f app
```

API доступно по адресу `http://localhost:8080/api`.

Документация: `http://localhost:8080/api/openapi.yaml`.

## Сценарий использования

Регистрация редактора:

```powershell
curl.exe -X POST http://localhost:8080/api/auth/register `
  -H "Content-Type: application/json" `
  -d '{"email":"editor@example.com","password":"strong-password"}'
```

Создание статьи:

```powershell
curl.exe -u editor@example.com:strong-password `
  -X POST http://localhost:8080/api/contents `
  -H "Content-Type: application/json" `
  -d '{"type":"ARTICLE","title":"Первая статья","body":"Текст","author":"Арсений Паниклов","publishedAt":"2026-11-14T12:00:00Z"}'
```

Публичное чтение и фиксация просмотра:

```powershell
curl.exe http://localhost:8080/api/contents/1/view
```

Топ контента по просмотрам:

```powershell
curl.exe "http://localhost:8080/api/analytics/top?limit=10"
```

Другие операции:

```text
GET    /api/contents
GET    /api/contents/{id}
PUT    /api/contents/{id}      (Basic Auth)
DELETE /api/contents/{id}      (Basic Auth)
```

## Redis

Каждый запрос `GET /api/contents/{id}/view` увеличивает оценку элемента в
Sorted Set `content:views` и общий счётчик `analytics:views:total`. Рейтинг
выбирается через `ZREVRANGE`. Карточки контента кэшируются на 60 секунд и
автоматически исключаются из кэша при обновлении или удалении.

## Проверка

```powershell
.\gradlew.bat clean test
.\gradlew.bat build
docker compose config
```

Остановка:

```powershell
docker compose down
```
